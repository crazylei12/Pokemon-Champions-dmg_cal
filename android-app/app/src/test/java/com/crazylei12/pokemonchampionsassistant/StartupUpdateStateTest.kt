package com.crazylei12.pokemonchampionsassistant

import org.junit.Assert.*
import org.junit.Test

class StartupUpdateStateTest {
    private val release = ReleaseInfo("v9.0.0", "新版", "完整说明", "https://example.invalid/release", "https://example.invalid/app.apk", null, false)

    @Test fun startupRunsOnlyOnceEvenBeforeCallbackAndAfterCompletion() {
        val state = StartupUpdateState()
        var calls = 0
        var complete: ((UpdateCheckResult) -> Unit)? = null
        val request: (UpdateChannel, (UpdateCheckResult) -> Unit) -> Unit = { _, callback -> calls++; complete = callback }
        state.checkOnce(UpdateChannel.STABLE, request)
        state.checkOnce(UpdateChannel.STABLE, request)
        assertEquals(1, calls)
        assertNull(state.availableRelease)
        complete!!(UpdateCheckResult.Available(release))
        state.checkOnce(UpdateChannel.STABLE, request)
        assertEquals(1, calls)
        assertEquals(release, state.availableRelease)
    }

    @Test fun failureCurrentAndNoReleaseDoNotShowBanner() {
        listOf(UpdateCheckResult.Failure("offline"), UpdateCheckResult.NoRelease("empty"), UpdateCheckResult.Current(release)).forEach { result ->
            val state = StartupUpdateState()
            state.checkOnce(UpdateChannel.STABLE) { _, callback -> callback(result) }
            assertNull(state.availableRelease)
        }
    }

    @Test fun channelChangeClearsBannerAndRejectsOldCallbackIncludingSwitchBack() {
        val state = StartupUpdateState()
        var callback: ((UpdateCheckResult) -> Unit)? = null
        state.checkOnce(UpdateChannel.STABLE) { _, done -> callback = done }
        state.changeChannel(UpdateChannel.PREVIEW)
        state.changeChannel(UpdateChannel.STABLE)
        callback!!(UpdateCheckResult.Available(release))
        assertNull(state.availableRelease)
        state.recordManualResult(UpdateChannel.STABLE, UpdateCheckResult.Available(release))
        assertEquals(release, state.availableRelease)
        state.changeChannel(UpdateChannel.PREVIEW)
        assertNull(state.availableRelease)
        state.recordManualResult(UpdateChannel.STABLE, UpdateCheckResult.Available(release))
        assertNull(state.availableRelease)
    }

    @Test fun manualResultTakesPrecedenceOverPendingStartupAndCurrentClearsBanner() {
        val state = StartupUpdateState()
        var callback: ((UpdateCheckResult) -> Unit)? = null
        state.checkOnce(UpdateChannel.PREVIEW) { channel, done -> assertEquals(UpdateChannel.PREVIEW, channel); callback = done }
        state.recordManualResult(UpdateChannel.PREVIEW, UpdateCheckResult.Available(release))
        callback!!(UpdateCheckResult.Current(release))
        assertEquals(release, state.availableRelease)
        state.recordManualResult(UpdateChannel.PREVIEW, UpdateCheckResult.Current(release))
        assertNull(state.availableRelease)
    }

    @Test fun transientManualFailurePreservesKnownUpdateAndSameChannelIsNoOp() {
        val state = StartupUpdateState()
        state.checkOnce(UpdateChannel.STABLE) { _, callback -> callback(UpdateCheckResult.Available(release)) }
        state.changeChannel(UpdateChannel.STABLE)
        state.recordManualResult(UpdateChannel.STABLE, UpdateCheckResult.Failure("offline"))
        assertEquals(release, state.availableRelease)
    }

    @Test fun standardDownloadFallsBackToReleasePageNotReplayApk() {
        assertEquals(release.standardApkUrl, startupUpdateUrl(release))
        assertEquals(release.pageUrl, startupUpdateUrl(release.copy(standardApkUrl = null, replayApkUrl = "https://example.invalid/replay.apk")))
    }
}
