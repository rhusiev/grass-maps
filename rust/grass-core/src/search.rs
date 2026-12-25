//! Per-keystroke query over a memory-mapped search section.
//!
//! Every query word is matched as a prefix, with typos by a Levenshtein automaton
//! intersected with the term FST. A place is a candidate when some word hits its
//! own name, a variant or a kind word; the other words may then hit its context
//! entities instead. Words are scored, never intersected.

use std::collections::HashMap;
use std::hash::{BuildHasherDefault, Hasher};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

use fst::automaton::Str;
use fst::{Automaton, IntoStreamer, Streamer};
use levenshtein_automata::{DFA, Distance, LevenshteinAutomatonBuilder, SINK_STATE};

use crate::error::CoreError;
use crate::fold;
use crate::format::{self, Field, PlaceRecord};
use crate::index::Index;
use crate::synonym;

/// Organic Maps' typo budget: none under 4 letters, 1 under 8, else 2.
const ONE_EDIT_MIN_CHARS: usize = 4;
const TWO_EDITS_MIN_CHARS: usize = 8;

/// Most place postings walked per query word, best terms first. Chosen, not derived.
const POSTINGS_BUDGET: usize = 20_000;
/// Most entity postings walked per query word. Chosen, not derived.
const ENTITY_BUDGET: usize = 2_000;
/// How often (in postings or terms) a query checks whether it was cancelled.
const CANCEL_CHECK_EVERY: usize = 4_096;

// Word match quality, 0-1.
const EXACT_TERM: f32 = 1.0;
const PREFIX_BASE: f32 = 0.7;
const PREFIX_COVERAGE: f32 = 0.2;
const TYPO_TERM_BASE: f32 = 0.8;
const TYPO_PREFIX_BASE: f32 = 0.6;
const TYPO_PER_EDIT: f32 = 0.2;
const OTHER_NAME_PENALTY: f32 = 0.05;
const KIND_WORD_PENALTY: f32 = 0.1;
const CONTEXT_PENALTY: f32 = 0.25;

// The linear score. Weights picked by hand, not calibrated.
const W_WORDS: f32 = 1.0;
const W_ALL_WORDS: f32 = 0.3;
const W_EXACT_NAME_WORD: f32 = 0.1;
/// A name that says only what was typed beats one that says more.
const W_NAME_COVERAGE: f32 = 0.05;
/// A place of the category the whole query names, over a place that only has
/// that word in its name: "аптека" is the nearest pharmacy, not a cafe called
/// "Кондитерська аптека".
const W_CATEGORY: f32 = 0.15;
const W_IMPORTANCE: f32 = 0.2;
const W_LOG_DISTANCE: f32 = 0.04;
/// Between two address rows that matched the same words, the shorter number is
/// the more specific match: "Білоцерківська вулиця 1" beats the "1-А" two
/// doors away, which the query's number also prefixes. The street's own length
/// says nothing: "Шевченка 10" is the avenue "Тараса Шевченка" nearby before a
/// plain "Шевченка" in a village. Chosen, not derived.
const W_ADDRESS_LENGTH: f32 = 0.01;
/// A street comes before the houses on it while no number is typed. Chosen.
const W_ADDRESS: f32 = 0.2;
const HOUSE_NUMBER_WORD_CHARS: usize = 2;
/// A query with a number means a house, before a residential complex that is
/// named after the same street and number.
const W_NUMBER_ASKS_FOR_HOUSE: f32 = 0.25;

/// Ranked places first considered for collapsing. A long street is a hundred
/// ways of one name, so the pool grows by [COLLAPSE_POOL_GROWTH] until it fills
/// the result or the matches run out.
const COLLAPSE_POOL: usize = 200;
const COLLAPSE_POOL_GROWTH: usize = 8;
/// Same name and kind closer than this is shown once. Chosen, not derived: an
/// area's node and its boundary centroid can sit kilometres apart.
const COLLAPSE_RADIUS_M: f64 = 100.0;
const AREA_COLLAPSE_RADIUS_M: f64 = 5_000.0;
/// A line that crosses into the next town is still one line at the crossing.
const LINE_COLLAPSE_RADIUS_M: f64 = 500.0;
const EARTH_RADIUS_M: f64 = 6_371_000.0;
const METRES_PER_KM: f64 = 1000.0;

#[derive(Default)]
pub struct FxHasher(u64);

impl Hasher for FxHasher {
    fn finish(&self) -> u64 {
        self.0
    }

    fn write(&mut self, bytes: &[u8]) {
        for &b in bytes {
            self.write_u64(u64::from(b));
        }
    }

    fn write_u32(&mut self, n: u32) {
        self.write_u64(u64::from(n));
    }

    fn write_u64(&mut self, n: u64) {
        self.0 = (self.0.rotate_left(5) ^ n).wrapping_mul(0x51_7c_c1_b7_27_22_0a_95);
    }
}

type FastMap<K, V> = HashMap<K, V, BuildHasherDefault<FxHasher>>;

/// What one query word resolved to: best score per place and per context entity.
#[derive(Default)]
pub struct WordMatches {
    places: FastMap<u32, f32>,
    entities: FastMap<u32, f32>,
}

impl WordMatches {
    /// Folds another spelling of the same query word into this one. A word and
    /// its synonyms are alternatives, not extra required words, so the merged
    /// match keeps the best quality a place reached by any of them.
    fn merge(&mut self, other: WordMatches) {
        for (place, score) in other.places {
            self.places
                .entry(place)
                .and_modify(|best| *best = best.max(score))
                .or_insert(score);
        }
        for (entity, score) in other.entities {
            self.entities
                .entry(entity)
                .and_modify(|best| *best = best.max(score))
                .or_insert(score);
        }
    }
}

fn max_edits(word: &str) -> u32 {
    let chars = word.chars().count();
    if word.chars().all(|c| c.is_ascii_digit()) || chars < ONE_EDIT_MIN_CHARS {
        0
    } else if chars < TWO_EDITS_MIN_CHARS {
        1
    } else {
        2
    }
}

/// Edits from `word` to the whole of `term`, and to its closest prefix.
fn edit_distances(word: &[char], term: &[char]) -> (usize, usize) {
    let mut row: Vec<usize> = (0..=term.len()).collect();
    for (i, &wc) in word.iter().enumerate() {
        let mut diagonal = row[0];
        row[0] = i + 1;
        for (j, &tc) in term.iter().enumerate() {
            let substitution = diagonal + usize::from(wc != tc);
            diagonal = row[j + 1];
            row[j + 1] = substitution.min(row[j] + 1).min(row[j + 1] + 1);
        }
    }
    (row[term.len()], *row.iter().min().unwrap_or(&0))
}

fn term_quality(word: &[char], term: &str) -> f32 {
    let term: Vec<char> = term.chars().collect();
    let coverage = word.len() as f32 / term.len().max(1) as f32;
    if term == word {
        return EXACT_TERM;
    }
    if term.starts_with(word) {
        return PREFIX_BASE + PREFIX_COVERAGE * coverage;
    }
    let (whole, prefix) = edit_distances(word, &term);
    if whole <= prefix {
        TYPO_TERM_BASE - TYPO_PER_EDIT * whole as f32
    } else {
        TYPO_PREFIX_BASE - TYPO_PER_EDIT * prefix as f32 + PREFIX_COVERAGE * coverage
    }
}

fn field_penalty(field: Field) -> f32 {
    match field {
        Field::PrimaryName => 0.0,
        Field::OtherName => OTHER_NAME_PENALTY,
        Field::KindWord => KIND_WORD_PENALTY,
    }
}

fn collect_terms<A: Automaton>(
    index: &Index,
    automaton: A,
    out: &mut Vec<(String, u64)>,
    cancel: &Cancel,
) -> Result<(), CoreError> {
    let mut stream = index.search().search(automaton).into_stream();
    let mut seen = 0usize;
    while let Some((key, offset)) = stream.next() {
        if seen % CANCEL_CHECK_EVERY == 0 && cancel.is_cancelled() {
            return Err(CoreError::Cancelled);
        }
        seen += 1;
        out.push((String::from_utf8_lossy(key).into_owned(), offset));
    }
    Ok(())
}

/// A prefix Levenshtein DFA from `levenshtein_automata`, run over the term FST.
/// fst 0.4.7's own `Levenshtein` missed Cyrillic terms at distance 1 ("двір" for "двір").
struct PrefixTypos(DFA);

impl Automaton for PrefixTypos {
    type State = u32;

    fn start(&self) -> u32 {
        self.0.initial_state()
    }

    fn is_match(&self, state: &u32) -> bool {
        matches!(self.0.distance(*state), Distance::Exact(_))
    }

    fn can_match(&self, state: &u32) -> bool {
        *state != SINK_STATE
    }

    fn accept(&self, state: &u32, byte: u8) -> u32 {
        self.0.transition(*state, byte)
    }
}

/// The parametric Levenshtein tables, one per edit budget; costly to build, so built once.
pub struct TypoAutomata {
    one_edit: LevenshteinAutomatonBuilder,
    two_edits: LevenshteinAutomatonBuilder,
}

impl TypoAutomata {
    pub fn new() -> Self {
        TypoAutomata {
            one_edit: LevenshteinAutomatonBuilder::new(1, true),
            two_edits: LevenshteinAutomatonBuilder::new(2, true),
        }
    }

    fn prefix_dfa(&self, word: &str, edits: u32) -> Option<PrefixTypos> {
        match edits {
            0 => None,
            1 => Some(PrefixTypos(self.one_edit.build_prefix_dfa(word))),
            _ => Some(PrefixTypos(self.two_edits.build_prefix_dfa(word))),
        }
    }
}

impl Default for TypoAutomata {
    fn default() -> Self {
        Self::new()
    }
}

/// Terms the word reaches: as a prefix, and within its typo budget with the first letter kept.
fn matching_terms(
    index: &Index,
    typos: &TypoAutomata,
    word: &str,
    cancel: &Cancel,
) -> Result<Vec<(String, u64)>, CoreError> {
    let mut out = Vec::new();
    let first: String = word.chars().take(1).collect();
    match typos.prefix_dfa(word, max_edits(word)) {
        Some(dfa) => collect_terms(
            index,
            dfa.intersection(Str::new(&first).starts_with()),
            &mut out,
            cancel,
        )?,
        None => collect_terms(index, Str::new(word).starts_with(), &mut out, cancel)?,
    }
    Ok(out)
}

/// Resolves one word and the categories it stands for; [CoreError::Cancelled]
/// when a newer keystroke superseded it.
///
/// A category is the same query word said another way, so its places fold into
/// one [WordMatches]. Adding the expansion as its own word
/// instead would divide the score by a longer word count and demand that a
/// pharmacy named "Пульс" match "аптека" too.
fn resolve(
    index: &Index,
    typos: &TypoAutomata,
    word: &str,
    cancel: &Cancel,
) -> Result<WordMatches, CoreError> {
    let mut matches = resolve_term(index, typos, word, cancel)?;
    if fold::is_number_word(word) {
        // Sections built before the numero sign folded to a space hold "№35" as
        // one term.
        let numbered = term_places(index, &format!("no{word}"), cancel)?;
        matches.merge(WordMatches {
            places: numbered
                .into_iter()
                .map(|(place, field)| (place, EXACT_TERM - field_penalty(field)))
                .collect(),
            entities: FastMap::default(),
        });
    }
    let chars: Vec<char> = word.chars().collect();
    let mut categories: Vec<(&str, f32)> = Vec::new();
    for (term, category) in synonym::kind_expansions(word) {
        let quality = term_quality(&chars, term) - KIND_WORD_PENALTY;
        match categories.iter_mut().find(|(known, _)| *known == category) {
            Some((_, best)) => *best = best.max(quality),
            None => categories.push((category, quality)),
        }
    }
    for (category, quality) in categories {
        let places = category_places(index, &[category], cancel)?;
        matches.merge(WordMatches {
            places: places.into_iter().map(|place| (place, quality)).collect(),
            entities: FastMap::default(),
        });
    }
    Ok(matches)
}

/// Every place whose kind is one of `categories`, each an OSM value
/// ("pharmacy") or a whole `key=value` tag ("railway=station").
///
/// The builder indexes the words of the kind string, so one word of the value
/// finds the places and the kind table decides which of them really are one:
/// "station" alone also names a charging station.
fn category_places(
    index: &Index,
    categories: &[&str],
    cancel: &Cancel,
) -> Result<Vec<u32>, CoreError> {
    let mut out = Vec::new();
    for category in categories {
        let value = tag_value(category);
        let words = fold::words(value);
        let Some(word) = words.iter().max_by_key(|word| word.len()) else {
            continue;
        };
        let mut wanted = Vec::with_capacity(index.kind_count() as usize);
        for kind in 0..index.kind_count() {
            let name = index.kind_name(kind as u16)?;
            wanted.push(name == *category || tag_value(name) == *category);
        }
        for (place, _) in term_places(index, word, cancel)? {
            if wanted.get(index.place(place)?.kind as usize) == Some(&true) {
                out.push(place);
            }
        }
    }
    Ok(out)
}

/// Every place that carries exactly `term`, with the field it carries it in.
fn term_places(index: &Index, term: &str, cancel: &Cancel) -> Result<Vec<(u32, Field)>, CoreError> {
    let Some(offset) = index.search().get(term) else {
        return Ok(Vec::new());
    };
    let bytes = index.postings();
    let mut pos = offset as usize;
    for _ in 0..format::get_varint(bytes, &mut pos)? {
        format::get_varint(bytes, &mut pos)?;
    }
    let mut out = Vec::new();
    let mut code = 0u32;
    for walked in 0..format::get_varint(bytes, &mut pos)? as usize {
        if walked % CANCEL_CHECK_EVERY == 0 && cancel.is_cancelled() {
            return Err(CoreError::Cancelled);
        }
        code = code.saturating_add(format::get_varint(bytes, &mut pos)? as u32);
        out.push((
            code >> format::FIELD_BITS,
            Field::from_bits(code & format::FIELD_MASK),
        ));
    }
    Ok(out)
}

/// The value of a `key=value` tag, or the text itself when it has no key.
fn tag_value(tag: &str) -> &str {
    tag.split_once('=').map_or(tag, |(_, value)| value)
}

/// What two rows of one name are when they are one thing to a reader.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum Likeness {
    /// A street, a square, a river or a railway, which OSM cuts into ways.
    Line,
    /// A stop, which OSM maps as a platform and a position on the road.
    Stop,
    /// Anything else, alike only within its own kind.
    Kind(u16),
}

/// What a kind means to the ranking, read once per section.
#[derive(Clone, Copy, Debug)]
struct KindTraits {
    /// Added to the score: how likely a reader means this kind by its name
    /// alone. Picked by hand, not calibrated.
    prominence: f32,
    likeness: Likeness,
}

impl KindTraits {
    fn of(id: u16, kind: &str) -> Self {
        let (key, value) = kind.split_once('=').unwrap_or((kind, ""));
        let prominence = match (key, value) {
            ("place", "city") => 0.25,
            ("place", "town") => 0.22,
            ("place", "borough" | "suburb" | "village") => 0.2,
            ("place", "square") => 0.15,
            ("place", "hamlet") | ("boundary", _) => 0.12,
            ("place", "neighbourhood" | "quarter") => 0.1,
            ("place", _) => 0.04,
            // A stop is named after the place beside it, and the place is what a
            // reader means: "Стрийський парк" is the park.
            ("highway", "bus_stop")
            | ("railway", "tram_stop")
            | ("public_transport", "platform" | "stop_position") => -0.08,
            ("highway", _) => 0.15,
            ("natural", "peak")
            | ("railway", "station")
            | ("amenity", "bus_station")
            | ("aeroway", "aerodrome") => 0.15,
            ("historic", "castle") | ("tourism", "attraction" | "museum") | ("amenity", "theatre") => 0.1,
            _ => 0.0,
        };
        let likeness = match (key, value) {
            ("highway", "bus_stop") | ("railway", "tram_stop") | ("public_transport", _) => Likeness::Stop,
            ("highway" | "waterway", _) | ("place", "square") | ("railway", "rail") => Likeness::Line,
            _ => Likeness::Kind(id),
        };
        KindTraits {
            prominence,
            likeness,
        }
    }

    fn read_all(index: &Index) -> Result<Vec<KindTraits>, CoreError> {
        (0..index.kind_count() as u16)
            .map(|id| Ok(KindTraits::of(id, index.kind_name(id)?)))
            .collect()
    }
}

fn resolve_term(
    index: &Index,
    typos: &TypoAutomata,
    word: &str,
    cancel: &Cancel,
) -> Result<WordMatches, CoreError> {
    if cancel.is_cancelled() {
        return Err(CoreError::Cancelled);
    }
    let chars: Vec<char> = word.chars().collect();
    let mut terms: Vec<(f32, usize, u64)> = matching_terms(index, typos, word, cancel)?
        .into_iter()
        .map(|(term, offset)| (term_quality(&chars, &term), term.len(), offset))
        .collect();
    terms.sort_unstable_by(|a, b| b.0.total_cmp(&a.0).then(a.1.cmp(&b.1)));
    let mut matches = WordMatches::default();
    let (mut walked, mut walked_entities) = (0usize, 0usize);
    let bytes = index.postings();
    for (quality, _, offset) in terms {
        if walked >= POSTINGS_BUDGET && walked_entities >= ENTITY_BUDGET {
            break;
        }
        let mut pos = offset as usize;
        let entity_count = format::get_varint(bytes, &mut pos)? as usize;
        let mut entity = 0u32;
        for _ in 0..entity_count {
            let delta = format::get_varint(bytes, &mut pos)? as u32;
            entity = entity.saturating_add(delta);
            if walked_entities < ENTITY_BUDGET {
                matches
                    .entities
                    .entry(entity)
                    .and_modify(|best| *best = best.max(quality))
                    .or_insert(quality);
            }
            walked_entities += 1;
        }
        let count = format::get_varint(bytes, &mut pos)? as usize;
        let mut code = 0u32;
        for _ in 0..count {
            if walked >= POSTINGS_BUDGET {
                break;
            }
            let delta = format::get_varint(bytes, &mut pos)? as u32;
            code = code.saturating_add(delta);
            let field = Field::from_bits(code & format::FIELD_MASK);
            let score = quality - field_penalty(field);
            matches
                .places
                .entry(code >> format::FIELD_BITS)
                .and_modify(|best| *best = best.max(score))
                .or_insert(score);
            walked += 1;
            if walked % CANCEL_CHECK_EVERY == 0 && cancel.is_cancelled() {
                return Err(CoreError::Cancelled);
            }
        }
    }
    Ok(matches)
}

/// A query's view of the token the caller sets when the keystroke is superseded.
pub struct Cancel<'a> {
    pub flag: &'a AtomicBool,
}

impl Cancel<'_> {
    fn is_cancelled(&self) -> bool {
        self.flag.load(Ordering::Relaxed)
    }
}

#[derive(Debug, Clone)]
pub struct Hit {
    pub id: u32,
    pub score: f32,
    pub name: String,
    pub kind: String,
    pub brand: Option<String>,
    pub context: String,
    pub lat: f64,
    pub lon: f64,
    pub is_area: bool,
    pub importance: u8,
}

fn distance_m(a: (f64, f64), b: (f64, f64)) -> f64 {
    let (lat1, lon1, lat2, lon2) = (
        a.0.to_radians(),
        a.1.to_radians(),
        b.0.to_radians(),
        b.1.to_radians(),
    );
    let h = ((lat2 - lat1) / 2.0).sin().powi(2)
        + lat1.cos() * lat2.cos() * ((lon2 - lon1) / 2.0).sin().powi(2);
    2.0 * EARTH_RADIUS_M * h.sqrt().asin()
}

fn lat_lon(record: &PlaceRecord) -> (f64, f64) {
    (
        f64::from(record.lat_e7) / format::COORD_SCALE,
        f64::from(record.lon_e7) / format::COORD_SCALE,
    )
}

/// The characters of an address's house number, with its block and suffix: 2
/// for "вулиця 1 Травня 10", 6 for "Личаківська 145 к2". Words of more than
/// [HOUSE_NUMBER_WORD_CHARS] letters without a digit belong to the street.
fn house_number_length(address: &str) -> usize {
    let has_digit = |word: &str| word.contains(|character: char| character.is_ascii_digit());
    let words: Vec<&str> = address.split_whitespace().collect();
    let after_street = words
        .iter()
        .rposition(|word| !has_digit(word) && word.chars().count() > HOUSE_NUMBER_WORD_CHARS)
        .map_or(0, |last| last + 1);
    words[after_street..].join(" ").chars().count()
}

/// The linear score of one candidate against every query word. A place that is
/// `in_category` is all the query asked for, whatever its name says.
fn score_place(
    index: &Index,
    place: u32,
    record: &PlaceRecord,
    words: &[Arc<WordMatches>],
    in_category: bool,
    prominence: f32,
    origin: Option<(f64, f64)>,
) -> Result<f32, CoreError> {
    let mut sum = 0.0;
    let mut used = 0;
    let mut exact_name_words = 0;
    let words = if in_category { &[] } else { words };
    for word in words {
        let named = word.places.get(&place).copied();
        let in_context = || {
            index
                .context_entities(record)
                .ok()
                .into_iter()
                .flatten()
                .filter_map(|e| word.entities.get(&e))
                .fold(None, |best: Option<f32>, &s| {
                    Some(best.map_or(s, |b| b.max(s)))
                })
                .map(|s| s - CONTEXT_PENALTY)
        };
        if let Some(score) = named.or_else(in_context) {
            sum += score;
            used += 1;
            exact_name_words +=
                usize::from(named.is_some_and(|s| s >= EXACT_TERM - OTHER_NAME_PENALTY));
        }
    }
    let mut score = if in_category {
        W_WORDS + W_EXACT_NAME_WORD + W_CATEGORY
    } else {
        W_WORDS * sum / words.len() as f32 + W_EXACT_NAME_WORD * exact_name_words as f32
    };
    if used == words.len() {
        score += W_ALL_WORDS;
    }
    // Within a category every place is of the kind that was asked for.
    if !in_category {
        score += prominence;
    }
    if record.flags & format::FLAG_ADDRESS != 0 {
        score -= W_ADDRESS
            + W_ADDRESS_LENGTH * house_number_length(index.place_name(record)?) as f32;
    } else if in_category {
        score += W_NAME_COVERAGE;
    } else {
        let name_words = index.place_name(record)?.split_whitespace().count().max(1);
        score += W_NAME_COVERAGE * (used as f32 / name_words as f32).min(1.0);
    }
    score += W_IMPORTANCE * f32::from(record.importance) / f32::from(u8::MAX);
    if let Some(origin) = origin {
        score -= W_LOG_DISTANCE
            * (1.0 + distance_m(origin, lat_lon(record)) / METRES_PER_KM).ln() as f32;
    }
    Ok(score)
}

/// The tags that name a brand or operator, most specific first. The result row
/// shows the first one a place carries instead of its generic category.
const BRAND_TAGS: [&str; 6] = [
    "brand:uk",
    "brand",
    "operator:uk",
    "operator",
    "brand:en",
    "operator:en",
];

/// The brand or operator a place is known by, from the feature component. A
/// section without a feature entry, or a place with no such tag, has none.
fn brand_of(index: &Index, place: u32) -> Option<String> {
    let feature = index.feature(place).ok().flatten()?;
    for key in BRAND_TAGS {
        let value = feature
            .tags
            .iter()
            .find(|(tag, _)| tag == key)
            .map(|(_, value)| value.trim());
        if let Some(value) = value.filter(|value| !value.is_empty()) {
            return Some(value.to_owned());
        }
    }
    None
}

pub fn hit(index: &Index, place: u32, score: f32) -> Result<Hit, CoreError> {
    let record = index.place(place)?;
    let (lat, lon) = lat_lon(&record);
    let context: Vec<&str> = index
        .context_entities(&record)?
        .into_iter()
        .filter_map(|e| index.entity_name(e).ok())
        .collect();
    Ok(Hit {
        id: place,
        score,
        name: index.place_name(&record)?.to_owned(),
        kind: index.kind_name(record.kind)?.to_owned(),
        brand: brand_of(index, place),
        context: context.join(", "),
        lat,
        lon,
        is_area: index.is_area(&record),
        importance: record.importance,
    })
}

/// Whether two rows would read as the same place listed twice.
fn is_same_place(
    index: &Index,
    traits: &[KindTraits],
    a: &PlaceRecord,
    b: &PlaceRecord,
) -> Result<bool, CoreError> {
    let likeness = |record: &PlaceRecord| traits.get(record.kind as usize).map(|kind| kind.likeness);
    if likeness(a) != likeness(b) || index.place_name(a)? != index.place_name(b)? {
        return Ok(false);
    }
    let apart = distance_m(lat_lon(a), lat_lon(b));
    if likeness(a) == Some(Likeness::Line) {
        return Ok(apart < LINE_COLLAPSE_RADIUS_M
            || index.context_entities(a)? == index.context_entities(b)?);
    }
    let radius = if index.is_area(a) {
        AREA_COLLAPSE_RADIUS_M
    } else {
        COLLAPSE_RADIUS_M
    };
    Ok(apart < radius)
}

/// The best `limit` places, each listed once.
fn best_places(
    index: &Index,
    traits: &[KindTraits],
    scored: &mut [(f32, u32)],
    limit: usize,
) -> Result<Vec<(f32, u32)>, CoreError> {
    let by_rank = |a: &(f32, u32), b: &(f32, u32)| b.0.total_cmp(&a.0).then(a.1.cmp(&b.1));
    let mut kept: Vec<(f32, u32, PlaceRecord)> = Vec::new();
    let mut start = 0;
    let mut pool = COLLAPSE_POOL.max(limit);
    while start < scored.len() && kept.len() < limit {
        let rest = &mut scored[start..];
        let taken = pool.min(rest.len());
        if taken < rest.len() {
            rest.select_nth_unstable_by(taken, by_rank);
        }
        rest[..taken].sort_unstable_by(by_rank);
        for &(score, place) in &rest[..taken] {
            let record = index.place(place)?;
            let mut duplicate = false;
            for (_, _, other) in &kept {
                duplicate = duplicate || is_same_place(index, traits, other, &record)?;
            }
            if !duplicate {
                kept.push((score, place, record));
                if kept.len() == limit {
                    break;
                }
            }
        }
        start += taken;
        pool *= COLLAPSE_POOL_GROWTH;
    }
    Ok(kept.into_iter().map(|(score, place, _)| (score, place)).collect())
}

/// One search box: keeps the previous keystroke's resolved words for reuse.
pub struct Session {
    index: Arc<Index>,
    typos: Arc<TypoAutomata>,
    pub origin: Option<(f64, f64)>,
    pub viewport: Option<Viewport>,
    pub reuse_words: bool,
    previous: FastMap<String, Arc<WordMatches>>,
    kinds: Vec<KindTraits>,
}

/// The visible map area a query is restricted to, in degrees (T-0206).
///
/// The search provider sets it while the caller searches "this area", so a
/// result outside the map is never offered. The edges are inclusive: a place
/// exactly on a screen edge is visible and is inside.
#[derive(Clone, Copy, Debug)]
pub struct Viewport {
    pub south: f64,
    pub west: f64,
    pub north: f64,
    pub east: f64,
}

impl Viewport {
    pub fn contains(&self, latitude: f64, longitude: f64) -> bool {
        latitude >= self.south
            && latitude <= self.north
            && longitude >= self.west
            && longitude <= self.east
    }
}

impl Session {
    pub fn new(index: Arc<Index>, typos: Arc<TypoAutomata>, origin: Option<(f64, f64)>) -> Self {
        Session {
            index,
            typos,
            origin,
            viewport: None,
            reuse_words: true,
            previous: FastMap::default(),
            kinds: Vec::new(),
        }
    }

    pub fn reset(&mut self) {
        self.previous.clear();
    }

    pub fn set_origin(&mut self, origin: Option<(f64, f64)>) {
        self.origin = origin;
    }

    pub fn set_viewport(&mut self, viewport: Option<Viewport>) {
        self.viewport = viewport;
    }

    /// Results for `text`; [CoreError::Cancelled] when the token was set.
    pub fn query(
        &mut self,
        text: &str,
        limit: usize,
        cancel: &Cancel,
    ) -> Result<Vec<Hit>, CoreError> {
        let expanded = synonym::expand_abbreviations(text);
        let mut words = fold::canonical_words(&expanded);
        let categories = synonym::categories(&words);
        // A house-number query names a street type every address on that kind
        // of street shares; the type word adds no discrimination and, as the
        // Lviv run measured, saturates the postings budget. Drop it only when
        // the query also carries a number, so "проспект Шевченка" still means
        // the avenue and not every "Шевченківський" place.
        let has_number = words.iter().any(|word| word.chars().any(|character| character.is_ascii_digit()));
        if has_number {
            words.retain(|word| !fold::is_street_type_word(word));
        }
        if words.is_empty() {
            return Ok(Vec::new());
        }
        // A bare house number names hundreds of houses and no street. Treat a
        // query with no letter as no search at all rather than walk number
        // postings that can only score an address row. A place whose whole
        // name is a number ("36", an allotment) therefore needs a word.
        if !words.iter().any(|word| word.chars().any(char::is_alphabetic)) {
            return Ok(Vec::new());
        }
        let mut resolved = Vec::with_capacity(words.len());
        let mut current = FastMap::default();
        for word in &words {
            let cached = self
                .reuse_words
                .then(|| self.previous.get(word).cloned())
                .flatten();
            let matches = match cached {
                Some(m) => m,
                None => Arc::new(resolve(&self.index, &self.typos, word, cancel)?),
            };
            current.insert(word.clone(), Arc::clone(&matches));
            resolved.push(matches);
        }
        self.previous = current;
        if self.kinds.is_empty() {
            self.kinds = KindTraits::read_all(&self.index)?;
        }
        let mut in_category = category_places(&self.index, &categories, cancel)?;
        in_category.sort_unstable();
        let mut candidates: Vec<u32> = resolved
            .iter()
            .flat_map(|w| w.places.keys().copied())
            .chain(in_category.iter().copied())
            .collect();
        candidates.sort_unstable();
        candidates.dedup();
        if cancel.is_cancelled() {
            return Err(CoreError::Cancelled);
        }
        let mut scored: Vec<(f32, u32)> = Vec::with_capacity(candidates.len());
        for &place in &candidates {
            let record = self.index.place(place)?;
            // The viewport is a filter, not a bonus: a place outside the map is
            // not a result at all, and it must not consume one of the `limit`
            // slots that an in-bounds place would have taken.
            if let Some(viewport) = self.viewport {
                let (latitude, longitude) = lat_lon(&record);
                if !viewport.contains(latitude, longitude) {
                    continue;
                }
            }
            let mut score = score_place(
                &self.index,
                place,
                &record,
                &resolved,
                in_category.binary_search(&place).is_ok(),
                self.kinds.get(record.kind as usize).map_or(0.0, |kind| kind.prominence),
                self.origin,
            )?;
            if has_number && record.flags & format::FLAG_ADDRESS != 0 {
                score += W_NUMBER_ASKS_FOR_HOUSE;
            }
            scored.push((score, place));
        }
        if cancel.is_cancelled() {
            return Err(CoreError::Cancelled);
        }
        best_places(&self.index, &self.kinds, &mut scored, limit)?
            .into_iter()
            .map(|(score, place)| hit(&self.index, place, score))
            .collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn edit_distances_cover_whole_and_prefix() {
        let chars = |s: &str| s.chars().collect::<Vec<_>>();
        assert_eq!(edit_distances(&chars("двир"), &chars("двір")), (1, 1));
        assert_eq!(
            edit_distances(&chars("славско"), &chars("славсько")),
            (1, 1)
        );
        assert_eq!(edit_distances(&chars("медов"), &chars("медовии")), (2, 0));
    }

    #[test]
    fn a_house_number_is_measured_without_its_street() {
        assert_eq!(house_number_length("проспект Тараса Шевченка 10"), 2);
        assert_eq!(house_number_length("вулиця 1 Травня 5"), 1);
        assert_eq!(house_number_length("Стрийська 1 А"), 3);
        assert_eq!(house_number_length("Личаківська вулиця 145 к2"), 6);
    }

    #[test]
    fn exact_beats_prefix_beats_typo() {
        let word: Vec<char> = "славсько".chars().collect();
        let exact = term_quality(&word, "славсько");
        let prefix = term_quality(&word, "славського");
        let typo = term_quality(&word, "славсъко");
        assert!(exact > prefix && prefix > typo, "{exact} {prefix} {typo}");
    }

    #[test]
    fn a_settlement_outranks_a_field_name_and_a_bus_stop_is_not_a_street() {
        let traits = |kind| KindTraits::of(0, kind);
        assert!(traits("place=town").prominence > traits("place=neighbourhood").prominence);
        assert!(traits("place=neighbourhood").prominence > traits("place=locality").prominence);
        assert!(traits("highway=residential").prominence > traits("highway=bus_stop").prominence);
        assert!(traits("leisure=park").prominence > traits("public_transport=platform").prominence);
        assert!(traits("public_transport=station").prominence > traits("railway=tram_stop").prominence);
        assert_eq!(traits("highway=bus_stop").likeness, traits("public_transport=platform").likeness);
        assert_eq!(traits("highway=pedestrian").likeness, traits("place=square").likeness);
    }

    #[test]
    fn viewport_edges_are_inclusive() {
        let viewport = Viewport {
            south: 49.8,
            west: 24.0,
            north: 49.9,
            east: 24.1,
        };
        assert!(viewport.contains(49.8, 24.0));
        assert!(viewport.contains(49.9, 24.1));
        assert!(viewport.contains(49.85, 24.05));
        assert!(!viewport.contains(49.7999, 24.05));
        assert!(!viewport.contains(49.85, 24.1001));
    }
}
