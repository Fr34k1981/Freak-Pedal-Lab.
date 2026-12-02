package com.freakpedallab.mobile

/**
 * Política pura para associar endpoints USB de áudio. Não escolhe microfone ou
 * alto-falante interno e pode ser testada sem hardware Android.
 */
internal object UsbAudioRoutePolicy {
    data class Endpoint(val id: Int, val name: String, val sampleRates: List<Int>)
    data class Pairing(
        val input: Endpoint,
        val output: Endpoint,
        val sampleRate: Int,
        val usedFallbackRate: Boolean
    )

    fun pair(inputs: List<Endpoint>, outputs: List<Endpoint>): Pairing? {
        if (inputs.isEmpty() || outputs.isEmpty()) return null
        val namedMatches = inputs.flatMap { input ->
            outputs.filter { output ->
                input.name.isNotBlank() && output.name.isNotBlank() &&
                    input.name.trim().equals(output.name.trim(), ignoreCase = true)
            }.map { output -> input to output }
        }
        val selected = when {
            namedMatches.size == 1 -> namedMatches.single()
            namedMatches.size > 1 -> return null
            inputs.size == 1 && outputs.size == 1 -> inputs.single() to outputs.single()
            else -> return null
        }
        val common = selected.first.sampleRates.toSet().intersect(selected.second.sampleRates.toSet())
        val preferred = when {
            48_000 in common -> 48_000
            44_100 in common -> 44_100
            common.isNotEmpty() -> common.minOrNull()!!
            else -> 48_000
        }
        return Pairing(selected.first, selected.second, preferred, common.isEmpty())
    }
}
