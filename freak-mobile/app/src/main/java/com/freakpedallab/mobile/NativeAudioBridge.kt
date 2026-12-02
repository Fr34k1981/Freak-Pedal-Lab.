package com.freakpedallab.mobile

/**
 * Ponte nativa Oboe para loopback USB explícito.
 * Esta camada não escolhe microfone/alto-falante interno como fallback.
 */
internal object NativeAudioBridge {
    val available: Boolean
        get() = try {
            System.loadLibrary("freak_audio")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }

    external fun configure(effectIds: IntArray, parameters: FloatArray, enabled: BooleanArray): String
    external fun start(inputDeviceId: Int, outputDeviceId: Int, sampleRate: Int): String
    external fun stop()
    external fun stats(): String
}
