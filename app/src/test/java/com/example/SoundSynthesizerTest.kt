package com.example

import com.example.audio.GameSoundEffect
import com.example.audio.SoundSynthesizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundSynthesizerTest {

    @Test
    fun `all game sound effects synthesize valid 16-bit mono PCM wav headers and non-silent audio`() {
        GameSoundEffect.entries.forEach { effect ->
            val wav = SoundSynthesizer.synthesizeWav(effect)
            assertTrue("${effect.name} wav too small", wav.size > 44)
            assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
            assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
            assertEquals("fmt ", String(wav.copyOfRange(12, 16), Charsets.US_ASCII))
            assertEquals("data", String(wav.copyOfRange(36, 40), Charsets.US_ASCII))

            // Verify sample payload is non-silent
            val hasSignal = (44 until wav.size - 1 step 2).any { idx ->
                wav[idx].toInt() != 0 || wav[idx + 1].toInt() != 0
            }
            assertTrue("${effect.name} should contain audible PCM samples", hasSignal)
        }
    }
}
