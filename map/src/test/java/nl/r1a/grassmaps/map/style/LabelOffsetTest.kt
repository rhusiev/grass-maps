package nl.r1a.grassmaps.map.style

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import nl.r1a.grassmaps.plugin.api.model.LayerId
import nl.r1a.grassmaps.plugin.api.model.LayerSpec
import nl.r1a.grassmaps.plugin.api.model.LayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A label that may flip sides keeps its distance from the icon on every side. */
class LabelOffsetTest {
    @Test
    fun aFlippingLabelTakesItsRadialOffsetFromTheOffset() {
        assertEquals(
            StyleExpression.value(JsonPrimitive(1.1)),
            radialOffset("""{"text-variable-anchor":["top","bottom"],"text-offset":[0,1.1]}"""),
        )
    }

    @Test
    fun anAuthoredRadialOffsetWins() {
        assertEquals(
            StyleExpression.value(JsonPrimitive(0.5)),
            radialOffset("""{"text-variable-anchor":["top"],"text-offset":[0,1.1],"text-radial-offset":0.5}"""),
        )
    }

    @Test
    fun aLabelWithOneAnchorKeepsItsPlainOffset() {
        assertNull(radialOffset("""{"text-offset":[0,1.1]}"""))
    }

    private fun radialOffset(layout: String) =
        StyleLayerCompiler
            .compile(LayerSpec(id = LayerId("poi"), type = LayerType.Symbol, layout = Json.parseToJsonElement(layout).jsonObject))
            .properties["text-radial-offset"]
}
