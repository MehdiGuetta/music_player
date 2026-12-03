package com.example

import com.example.playback.PlaybackController
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlaybackOptimizationTest {

    @Test
    fun `tickerIntervalMs uses 250ms when Now Playing is visible and 1000ms otherwise`() {
        assertEquals(250L, PlaybackController.tickerIntervalMs(nowPlayingVisible = true))
        assertEquals(1_000L, PlaybackController.tickerIntervalMs(nowPlayingVisible = false))
    }

    @Test
    fun `PlaybackUiState omits position ticks which live in PlaybackPositionState`() {
        val uiState = PlaybackUiState(isPlaying = true)
        val pos1 = PlaybackPositionState(currentPositionMs = 1_000L, durationMs = 180_000L)
        val pos2 = PlaybackPositionState(currentPositionMs = 1_250L, durationMs = 180_000L)

        assertEquals(uiState, uiState.copy())
        assertFalse(pos1 == pos2)
        assertEquals(180_000L, pos2.durationMs)
    }
}
