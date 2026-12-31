package com.bily31.auroraquest.data

import com.bily31.auroraquest.engine.GameAction
import com.bily31.auroraquest.engine.GameEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaveCodecTest {
    @Test
    fun stateRoundTripPreservesEverythingIncludingRngCounter() {
        var state = GameEngine.newGame(12345L)
        state = GameEngine.reduce(state, GameAction.Scan)
        val decoded = SaveCodec.decodeState(SaveCodec.encodeState(state))
        assertEquals(state, decoded)
        assertEquals(state.rngCounter, decoded?.rngCounter)
    }

    @Test
    fun restoredStateContinuesIdenticallyToOriginal() {
        val state = GameEngine.reduce(GameEngine.newGame(777L), GameAction.Scan)
        val restored = SaveCodec.decodeState(SaveCodec.encodeState(state))!!
        val next = GameEngine.reduce(state, GameAction.Scan)
        val nextRestored = GameEngine.reduce(restored, GameAction.Scan)
        assertEquals(next, nextRestored)
    }

    @Test
    fun settingsRoundTrip() {
        val settings = AppSettings(accentIndex = 2, reducedMotion = true, textScale = 1.2f)
        assertEquals(settings, SaveCodec.decodeSettings(SaveCodec.encodeSettings(settings)))
    }

    @Test
    fun corruptedDataDecodesToNull() {
        assertNull(SaveCodec.decodeState("{not valid json"))
        assertNull(SaveCodec.decodeSettings("garbage"))
    }
}
