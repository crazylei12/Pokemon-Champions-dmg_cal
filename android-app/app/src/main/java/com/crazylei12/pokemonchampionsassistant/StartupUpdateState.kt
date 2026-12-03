package com.crazylei12.pokemonchampionsassistant

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Main-thread, process-lifetime state. No Activity or Context is retained. */
internal class StartupUpdateState {
    var availableRelease by mutableStateOf<ReleaseInfo?>(null)
        private set
    private var started = false
    private var channel = UpdateChannel.STABLE
    private var generation = 0

    fun checkOnce(
        selectedChannel: UpdateChannel,
        request: (UpdateChannel, (UpdateCheckResult) -> Unit) -> Unit,
    ) {
        if (started) return
        started = true
        changeChannel(selectedChannel)
        val requestedGeneration = generation
        request(selectedChannel) { result ->
            if (generation == requestedGeneration) applyResult(result)
        }
    }

    fun changeChannel(selectedChannel: UpdateChannel) {
        if (channel == selectedChannel) return
        channel = selectedChannel
        generation++
        availableRelease = null
    }

    fun recordManualResult(selectedChannel: UpdateChannel, result: UpdateCheckResult) {
        if (channel != selectedChannel) return
        generation++ // A completed manual check supersedes the startup request.
        applyResult(result)
    }

    private fun applyResult(result: UpdateCheckResult) {
        // A transient manual failure must not erase a known available update.
        if (result !is UpdateCheckResult.Failure) {
            availableRelease = (result as? UpdateCheckResult.Available)?.release
        }
    }
}

internal fun startupUpdateUrl(release: ReleaseInfo): String =
    release.standardApkUrl ?: release.pageUrl
