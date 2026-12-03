package com.freakpedallab.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativePedalMappingTest {
    @Test
    fun everyCatalogPedalHasAStableNativeId() {
        val effects = PedalEffectsCatalog.groups.flatMap { it.effects }
        val mapped = effects.map { NativePedalMapping.effectId(it.name) }

        assertEquals("O catálogo deve mapear os 18 pedais", 18, effects.size)
        assertTrue("Todo pedal do catálogo deve ter ID nativo", mapped.all { it in 1..18 })
        assertEquals("IDs devem ser únicos e cobrir 1 a 18", (1..18).toList(), mapped.sorted())
    }

    @Test
    fun unknownEffectsMustNeverEnterNativeDsp() {
        assertEquals(0, NativePedalMapping.effectId("Efeito inventado"))
        assertTrue(!NativePedalMapping.supports("Efeito inventado"))
    }

    @Test
    fun pitchShifterLooperAndTunerAreExplicitlyTechnicalBypass() {
        assertTrue(NativePedalMapping.isTechnicalBypass("Oitavador / Pitch Shifter"))
        assertTrue(NativePedalMapping.isTechnicalBypass("Looper"))
        assertTrue(NativePedalMapping.isTechnicalBypass("Afinador (Tuner)"))
        assertTrue(!NativePedalMapping.hasRealtimeImplementation("Oitavador / Pitch Shifter"))
    }

    @Test
    fun utilityEffectsRemainMappedButAreExplicitlyBypassedInNativeEngine() {
        assertEquals(17, NativePedalMapping.effectId("Looper"))
        assertEquals(18, NativePedalMapping.effectId("Afinador (Tuner)"))
    }
}
