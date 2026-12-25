package nl.r1a.grassmaps.plugins.downloads.ui

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import nl.r1a.grassmaps.plugin.api.command.Command
import nl.r1a.grassmaps.plugin.api.command.CommandDispatcher
import nl.r1a.grassmaps.plugin.api.command.CommandPolicy
import nl.r1a.grassmaps.plugin.api.command.CommandResult
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.DownloadsState
import nl.r1a.grassmaps.plugin.api.model.MobileDataPolicy

/**
 * The downloads commands (T-0504). Each returns the published screen state, so
 * the control channel sees exactly what the screen draws.
 *
 * The transfer commands run on the IO dispatcher: a download that starts, or a
 * cancel that waits for the work directory to go, may take the length of a
 * package rather than a frame. The set-server command takes the token as a
 * parameter and never returns it.
 */
private val TRANSFER_POLICY: CommandPolicy =
    CommandPolicy(
        undoable = false,
        allowlistedForControl = true,
        dispatcher = CommandDispatcher.IO,
    )

private val VIEW_POLICY: CommandPolicy =
    CommandPolicy(
        undoable = false,
        allowlistedForControl = false,
        dispatcher = CommandDispatcher.DEFAULT,
    )

/** Fetches the catalogue and re-reads what is on the phone. */
class DownloadsRefreshCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.refresh,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Fetches the map catalogue again and re-reads the installed packages.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> = session.result(session.refresh())
}

/** Fetches the catalogue, then queues every installed region that has a newer version. */
class UpdateAllRegionsCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.updateAll,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Fetches the map catalogue again and queues every installed region that has a newer version.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> = session.result(session.updateAll())
}

/** Queues one region's package. Parameter: region. */
class DownloadRegionCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.downloadRegion,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Queues one region's package and returns the screen state. Parameter: region.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val region = params.text(PARAM_REGION) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.download(region))
    }
}

/** Cancels one region's download once its work directory is gone. Parameter: region. */
class CancelRegionDownloadCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.cancelRegion,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Cancels a region's download and returns the state once its work directory is gone. Parameter: region.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val region = params.text(PARAM_REGION) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.cancel(region))
    }
}

/** Removes an installed region. Parameter: region. */
class RemoveRegionCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.removeRegion,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Removes an installed region from the phone. Parameter: region.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val region = params.text(PARAM_REGION) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.remove(region))
    }
}

/** Starts a visit to the screen, so it shows neither an old search nor an old position. */
class OpenDownloadsCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.open,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Starts a visit to the downloads screen: clears the search and looks up the region the phone is in again.",
        policy = VIEW_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> = session.result(session.open())
}

/**
 * Opens one region's sheet. Parameter: region; an empty region closes the sheet
 * and a missing parameter is invalid input.
 */
class SelectRegionCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.selectRegion,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Opens the sheet of one region, or closes it with an empty region. Parameter: region.",
        policy = VIEW_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val region = params.rawText(PARAM_REGION) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.select(region))
    }
}

/**
 * Filters the regions by name. Parameter: query; an empty query clears the
 * search and a missing parameter is invalid input.
 */
class SearchRegionsCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.search,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Filters the regions by Ukrainian or English name, or clears the filter with an empty query. Parameter: query.",
        policy = VIEW_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val query = params.rawText(PARAM_QUERY) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.search(query))
    }
}

/**
 * Sets the server and its optional token. Parameters: url, and optionally token.
 *
 * `token` may be absent or empty, which clears the stored token: a tokenless
 * server needs no header at all. The value is passed to the store and is never
 * echoed in a result, a state or a log line.
 */
class SetMapServerCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.setServer,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc =
            "Sets the map server and its optional download token, then fetches the catalogue. " +
                "Parameters: url, and optionally token; an empty token clears it.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val url = params.text(PARAM_URL) ?: return Outcome.Failure(AppError.InvalidInput)
        val token = params.rawText(PARAM_TOKEN)?.trim()?.takeIf { it.isNotEmpty() }
        return session.result(session.setServer(url, token))
    }
}

/** Sets whether downloads may use mobile data. Parameter: policy, `wifi_only` or `any`. */
class SetMobileDataPolicyCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.setMobileData,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Sets the mobile-data download policy. Parameter: policy, wifi_only or any.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val policy =
            when (params.text(PARAM_POLICY)) {
                POLICY_WIFI_ONLY -> MobileDataPolicy.WIFI_ONLY
                POLICY_ANY -> MobileDataPolicy.ANY
                else -> return Outcome.Failure(AppError.InvalidInput)
            }
        return session.result(session.setMobileData(policy))
    }
}

/**
 * Turns the on-screen downloads switch on or off. The host writes the privacy
 * switch the network gate reads, so this command grants no access on its own.
 * Parameter: enabled, a boolean.
 */
class SetDownloadsEnabledCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.setDownloadsEnabled,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Turns map downloads on or off through the privacy switch. Parameter: enabled, true or false.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val enabled = params.bool(PARAM_ENABLED) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.setDownloadsEnabled(enabled))
    }
}

/** Turns the monthly automatic update on or off. Parameter: enabled, a boolean. */
class SetAutoUpdateCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.setAutoUpdate,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Turns the monthly automatic map update on or off. Parameter: enabled, true or false.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> {
        val enabled = params.bool(PARAM_ENABLED) ?: return Outcome.Failure(AppError.InvalidInput)
        return session.result(session.setAutoUpdate(enabled))
    }
}

/** Lets the downloads that wait for Wi-Fi run on mobile data now. */
class UseMobileDataNowCommand(
    private val session: DownloadsUiSession,
) : Command<JsonElement, DownloadsState>(
        id = DownloadsUiContract.useMobileDataNow,
        paramsSerializer = JsonElement.serializer(),
        resultSerializer = DownloadsState.serializer(),
        doc = "Lets the downloads that wait for Wi-Fi continue on mobile data until the queue is empty.",
        policy = TRANSFER_POLICY,
    ) {
    override suspend fun execute(params: JsonElement): Outcome<CommandResult<DownloadsState>> = session.result(session.useMobileDataNow())
}

private fun DownloadsUiSession.result(outcome: Outcome<DownloadsState>): Outcome<CommandResult<DownloadsState>> =
    when (outcome) {
        is Outcome.Success -> Outcome.Success(CommandResult(outcome.value))
        is Outcome.Failure -> outcome
    }

private fun JsonElement.text(key: String): String? {
    val json = this as? JsonObject ?: return null
    return (json[key] as? JsonPrimitive)
        ?.takeIf { primitive -> primitive.isString }
        ?.contentOrNull
        ?.trim()
        ?.takeIf { value -> value.isNotEmpty() }
}

/** A boolean parameter such as `enabled`. */
private fun JsonElement.bool(key: String): Boolean? {
    val json = this as? JsonObject ?: return null
    return (json[key] as? JsonPrimitive)?.booleanOrNull
}

/** A string parameter that may be empty, such as a cleared token. */
private fun JsonElement.rawText(key: String): String? {
    val json = this as? JsonObject ?: return null
    return (json[key] as? JsonPrimitive)
        ?.takeIf { primitive -> primitive.isString }
        ?.contentOrNull
}

private const val PARAM_REGION = "region"
private const val PARAM_QUERY = "query"
private const val PARAM_URL = "url"
private const val PARAM_TOKEN = "token"
private const val PARAM_POLICY = "policy"
private const val PARAM_ENABLED = "enabled"
private const val POLICY_WIFI_ONLY = "wifi_only"
private const val POLICY_ANY = "any"
