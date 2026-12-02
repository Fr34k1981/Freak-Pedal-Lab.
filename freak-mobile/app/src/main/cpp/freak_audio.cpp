#include <oboe/Oboe.h>
#include <jni.h>
#include <atomic>
#include <cstdint>
#include <cstdio>
#include <memory>
#include <mutex>
#include <string>

namespace {
constexpr uint32_t kCapacity = 1u << 15;
constexpr uint32_t kMask = kCapacity - 1;

class SampleRing {
public:
    void reset() {
        read_.store(0, std::memory_order_relaxed);
        write_.store(0, std::memory_order_relaxed);
        overruns_.store(0, std::memory_order_relaxed);
        underruns_.store(0, std::memory_order_relaxed);
    }
    void push(const float* src, int32_t count) {
        auto w = write_.load(std::memory_order_relaxed);
        auto r = read_.load(std::memory_order_acquire);
        for (int32_t i = 0; i < count; ++i) {
            const auto next = (w + 1) & kMask;
            if (next == r) {
                overruns_.fetch_add(1, std::memory_order_relaxed);
                continue; // never block the real-time input callback
            }
            data_[w] = src[i];
            w = next;
        }
        write_.store(w, std::memory_order_release);
    }
    int32_t pop(float* dst, int32_t count) {
        auto r = read_.load(std::memory_order_relaxed);
        const auto w = write_.load(std::memory_order_acquire);
        int32_t copied = 0;
        while (copied < count && r != w) {
            dst[copied++] = data_[r];
            r = (r + 1) & kMask;
        }
        read_.store(r, std::memory_order_release);
        if (copied < count) underruns_.fetch_add(count - copied, std::memory_order_relaxed);
        return copied;
    }
    uint64_t overruns() const { return overruns_.load(std::memory_order_relaxed); }
    uint64_t underruns() const { return underruns_.load(std::memory_order_relaxed); }
private:
    float data_[kCapacity]{};
    std::atomic<uint32_t> read_{0}, write_{0};
    std::atomic<uint64_t> overruns_{0}, underruns_{0};
};

class InputCallback final : public oboe::AudioStreamDataCallback {
public:
    explicit InputCallback(SampleRing& ring) : ring_(ring) {}
    oboe::DataCallbackResult onAudioReady(oboe::AudioStream*, void* audioData, int32_t frames) override {
        ring_.push(static_cast<const float*>(audioData), frames);
        return oboe::DataCallbackResult::Continue;
    }
private:
    SampleRing& ring_;
};

class OutputCallback final : public oboe::AudioStreamDataCallback {
public:
    explicit OutputCallback(SampleRing& ring) : ring_(ring) {}
    oboe::DataCallbackResult onAudioReady(oboe::AudioStream*, void* audioData, int32_t frames) override {
        auto* output = static_cast<float*>(audioData);
        const int32_t copied = ring_.pop(output, frames);
        for (int32_t i = copied; i < frames; ++i) output[i] = 0.0f;
        return oboe::DataCallbackResult::Continue;
    }
private:
    SampleRing& ring_;
};

class UsbAudioBridge {
public:
    UsbAudioBridge() : inputCallback_(ring_), outputCallback_(ring_) {}
    std::string start(int32_t inputId, int32_t outputId, int32_t sampleRate) {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        stopLocked();
        if (inputId < 0 || outputId < 0) return "ERRO: IDs USB inválidos.";
        if (sampleRate < 8000 || sampleRate > 192000) return "ERRO: taxa de amostragem inválida.";
        ring_.reset();
        auto result = openInput(inputId, sampleRate);
        if (result != oboe::Result::OK) return std::string("ERRO ENTRADA: ") + oboe::convertToText(result);
        if (inputStream_->getDeviceId() != inputId) {
            stopLocked();
            return "ERRO: Oboe não confirmou a rota USB de entrada solicitada.";
        }
        result = openOutput(outputId, sampleRate);
        if (result != oboe::Result::OK) {
            stopLocked();
            return std::string("ERRO SAÍDA: ") + oboe::convertToText(result);
        }
        if (outputStream_->getDeviceId() != outputId) {
            stopLocked();
            return "ERRO: Oboe não confirmou a rota USB de saída solicitada.";
        }
        result = inputStream_->requestStart();
        if (result != oboe::Result::OK) {
            stopLocked();
            return std::string("ERRO AO INICIAR ENTRADA: ") + oboe::convertToText(result);
        }
        result = outputStream_->requestStart();
        if (result != oboe::Result::OK) {
            stopLocked();
            return std::string("ERRO AO INICIAR SAÍDA: ") + oboe::convertToText(result);
        }
        active_.store(true, std::memory_order_release);
        char report[192];
        std::snprintf(report, sizeof(report),
            "USB AUDIO ATIVO • IN %d • OUT %d • %d Hz • mono float • %s/%s",
            inputId, outputId, sampleRate,
            inputStream_->getSharingMode() == oboe::SharingMode::Exclusive ? "exclusive" : "shared",
            outputStream_->getSharingMode() == oboe::SharingMode::Exclusive ? "exclusive" : "shared");
        return report;
    }
    void stop() {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        stopLocked();
    }
    std::string stats() const {
        char report[192];
        std::snprintf(report, sizeof(report), "Ativo: %s\nUnderruns: %llu amostras\nOverruns: %llu amostras",
            active_.load(std::memory_order_acquire) ? "sim" : "não",
            static_cast<unsigned long long>(ring_.underruns()),
            static_cast<unsigned long long>(ring_.overruns()));
        return report;
    }
private:
    oboe::Result openInput(int32_t id, int32_t rate) {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Input)
            ->setDeviceId(id)->setSampleRate(rate)->setChannelCount(1)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelConversionAllowed(true)
            ->setFormatConversionAllowed(true)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setDataCallback(&inputCallback_);
        builder.setSharingMode(oboe::SharingMode::Exclusive);
        auto result = builder.openStream(inputStream_);
        if (result != oboe::Result::OK) {
            builder.setSharingMode(oboe::SharingMode::Shared);
            result = builder.openStream(inputStream_);
        }
        return result;
    }
    oboe::Result openOutput(int32_t id, int32_t rate) {
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
            ->setDeviceId(id)->setSampleRate(rate)->setChannelCount(1)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelConversionAllowed(true)
            ->setFormatConversionAllowed(true)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setDataCallback(&outputCallback_);
        builder.setSharingMode(oboe::SharingMode::Exclusive);
        auto result = builder.openStream(outputStream_);
        if (result != oboe::Result::OK) {
            builder.setSharingMode(oboe::SharingMode::Shared);
            result = builder.openStream(outputStream_);
        }
        return result;
    }
    void stopLocked() {
        active_.store(false, std::memory_order_release);
        if (outputStream_) {
            outputStream_->requestStop();
            outputStream_->close();
            outputStream_.reset();
        }
        if (inputStream_) {
            inputStream_->requestStop();
            inputStream_->close();
            inputStream_.reset();
        }
    }
    SampleRing ring_;
    InputCallback inputCallback_;
    OutputCallback outputCallback_;
    std::shared_ptr<oboe::AudioStream> inputStream_, outputStream_;
    mutable std::mutex lifecycleMutex_;
    std::atomic<bool> active_{false};
};

UsbAudioBridge bridge;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_freakpedallab_mobile_NativeAudioBridge_start(JNIEnv* env, jobject, jint inputId, jint outputId, jint sampleRate) {
    const auto result = bridge.start(inputId, outputId, sampleRate);
    return env->NewStringUTF(result.c_str());
}
extern "C" JNIEXPORT void JNICALL
Java_com_freakpedallab_mobile_NativeAudioBridge_stop(JNIEnv*, jobject) {
    bridge.stop();
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_freakpedallab_mobile_NativeAudioBridge_stats(JNIEnv* env, jobject) {
    const auto result = bridge.stats();
    return env->NewStringUTF(result.c_str());
}
