#include <oboe/Oboe.h>
#include <jni.h>
#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <memory>
#include <mutex>
#include <string>
#include <type_traits>

namespace {
constexpr uint32_t kCapacity = 1u << 15;
constexpr uint32_t kMask = kCapacity - 1;
constexpr int kMaxNodes = 18;
constexpr int kMaxSampleRate = 192'000;
constexpr int kMaxDelayMs = 750;
// Reserva o atraso máximo de 750 ms mesmo na maior taxa aceita pelo backend.
constexpr int kDelaySize = (kMaxSampleRate * kMaxDelayMs / 1000) + 1;
static_assert(kDelaySize > kMaxSampleRate * kMaxDelayMs / 1000, "Delay buffer must cover the full configured delay");
static_assert(std::atomic<uint32_t>::is_always_lock_free, "Audio ring requires lock-free 32-bit atomics");

class SampleRing {
public:
    void reset() {
        read_.store(0, std::memory_order_relaxed);
        write_.store(0, std::memory_order_relaxed);
        readPosition_ = 0.0;
        overruns_.store(0, std::memory_order_relaxed);
        underruns_.store(0, std::memory_order_relaxed);
    }
    void pushInterleaved(const float* src, int32_t frames, int32_t channels) {
        if (channels < 1 || channels > 8) {
            overruns_.fetch_add(static_cast<uint32_t>(std::max(frames, 0)), std::memory_order_relaxed);
            return;
        }
        auto w = write_.load(std::memory_order_relaxed);
        const auto r = read_.load(std::memory_order_acquire);
        for (int32_t frame = 0; frame < frames; ++frame) {
            if (w - r >= kCapacity) {
                overruns_.fetch_add(1, std::memory_order_relaxed);
                continue;
            }
            float mono = 0.0f;
            for (int32_t channel = 0; channel < channels; ++channel) {
                const float sample = src[frame * channels + channel];
                mono += std::isfinite(sample) ? sample : 0.0f;
            }
            data_[w & kMask] = mono / static_cast<float>(channels);
            ++w;
        }
        write_.store(w, std::memory_order_release);
    }
    void pop(float* dst, int32_t count) {
        const auto w = write_.load(std::memory_order_acquire);
        for (int32_t i = 0; i < count; ++i) {
            const auto index = static_cast<uint32_t>(readPosition_);
            const uint32_t available = w - index;
            if (available < 2 || available > kCapacity) {
                // Sem amostras válidas: silencia e ancora o cursor no produtor.
                // Não avança além de write_: isso evita underflow unsigned e áudio obsoleto.
                dst[i] = 0.0f;
                underruns_.fetch_add(1, std::memory_order_relaxed);
                readPosition_ = static_cast<double>(w);
                continue;
            }
            const float fraction = static_cast<float>(readPosition_ - static_cast<double>(index));
            const float a = data_[index & kMask];
            const float b = data_[(index + 1u) & kMask];
            dst[i] = a + (b - a) * fraction;

            // Pequena correção adaptativa de clock entre os dois streams USB independentes.
            // Interpolação linear e correção limitada a 500 ppm; sem locks ou alocações no callback.
            const double error = static_cast<double>(available) - 256.0;
            const double step = 1.0 + std::clamp(error * 0.000001, -0.0005, 0.0005);
            readPosition_ += step;
            if (readPosition_ >= 4294967296.0) readPosition_ -= 4294967296.0;
        }
        read_.store(static_cast<uint32_t>(readPosition_), std::memory_order_release);
    }
    uint64_t overruns() const { return overruns_.load(std::memory_order_relaxed); }
    uint64_t underruns() const { return underruns_.load(std::memory_order_relaxed); }
private:
    float data_[kCapacity]{};
    std::atomic<uint32_t> read_{0}, write_{0};
    double readPosition_ = 0.0; // somente a thread de saída acessa
    std::atomic<uint32_t> overruns_{0}, underruns_{0};
};

struct NodeConfig {
    std::atomic<int> type{0};
    std::atomic<bool> enabled{false};
    std::atomic<float> p[4];
};

struct DspState {
    float low = 0.0f, low2 = 0.0f, previous = 0.0f;
    float envelope = 0.0f, gate = 1.0f;
    double phase = 0.0;
    uint32_t delayPos = 0;
    std::array<float, kDelaySize> delay{};

    void reset() {
        low = low2 = previous = envelope = 0.0f;
        gate = 1.0f;
        phase = 0.0;
        delayPos = 0;
        delay.fill(0.0f);
    }
};

class DspProcessor {
public:
    std::string configure(const int* ids, const float* params, const bool* enabled, int count) {
        if (count < 0 || count > kMaxNodes) return "ERRO: limite de 18 pedais excedido.";
        int bypassed = 0;
        for (int i = 0; i < kMaxNodes; ++i) states_[i].reset();
        for (int i = 0; i < count; ++i) {
            config_[i].type.store(ids[i], std::memory_order_relaxed);
            config_[i].enabled.store(enabled[i], std::memory_order_relaxed);
            for (int p = 0; p < 4; ++p) {
                config_[i].p[p].store(std::clamp(params[i * 4 + p], 0.0f, 100.0f), std::memory_order_relaxed);
            }
            if (ids[i] == 16 || ids[i] == 17 || ids[i] == 18) ++bypassed; // Pitch Shifter experimental, Looper e afinador permanecem em bypass.
        }
        count_.store(count, std::memory_order_release);
        char report[160];
        std::snprintf(report, sizeof(report), "CADEIA DSP CONFIGURADA • %d pedal(is) • %d em bypass técnico",
                      count, bypassed);
        return report;
    }

    void resetStates() {
        for (auto& state : states_) state.reset();
    }

    void process(float* samples, int32_t frames, int sampleRate) {
        struct Snapshot { int type; bool enabled; float p0, p1, p2, p3; };
        Snapshot snapshot[kMaxNodes]{};
        const int count = count_.load(std::memory_order_acquire);
        // Lê os parâmetros uma vez por bloco, nunca uma vez por amostra.
        for (int i = 0; i < count; ++i) {
            snapshot[i].type = config_[i].type.load(std::memory_order_relaxed);
            snapshot[i].enabled = config_[i].enabled.load(std::memory_order_relaxed);
            snapshot[i].p0 = config_[i].p[0].load(std::memory_order_relaxed);
            snapshot[i].p1 = config_[i].p[1].load(std::memory_order_relaxed);
            snapshot[i].p2 = config_[i].p[2].load(std::memory_order_relaxed);
            snapshot[i].p3 = config_[i].p[3].load(std::memory_order_relaxed);
        }
        for (int32_t frame = 0; frame < frames; ++frame) {
            float value = samples[frame];
            for (int i = 0; i < count; ++i) {
                const auto& node = snapshot[i];
                if (!node.enabled) continue;
                value = processOne(value, node.type, node.p0, node.p1, node.p2, node.p3,
                                   states_[i], sampleRate);
            }
            samples[frame] = std::isfinite(value) ? std::clamp(value, -1.0f, 1.0f) : 0.0f;
        }
    }

    int count() const { return count_.load(std::memory_order_acquire); }

private:
    static float unit(float value) { return std::clamp(value, 0.0f, 100.0f) / 100.0f; }
    static float delayed(const DspState& s, int lag) {
        lag = std::clamp(lag, 1, kDelaySize - 1);
        return s.delay[(s.delayPos + kDelaySize - lag) % kDelaySize];
    }
    static float processOne(float x, int type, float p0, float p1, float p2, float p3,
                            DspState& s, int sampleRate) {
        constexpr double twoPi = 6.283185307179586;
        switch (type) {
            case 1: // Overdrive
            case 2: // Distortion
            case 3: { // Fuzz
                const float amount = unit(p0);
                const float drive = type == 1 ? 1.0f + amount * 9.0f :
                                    type == 2 ? 1.0f + amount * 18.0f : 2.0f + amount * 22.0f;
                const float shaped = std::tanh(x * drive * (type == 3 ? 2.0f : 1.0f));
                const float tone = unit(p1);
                s.low += 0.06f * (shaped - s.low);
                const float color = s.low * (1.0f - tone * 0.45f) + shaped * (tone * 0.45f);
                const float level = unit(p2);
                return color * (0.35f + level * 1.1f);
            }
            case 4: // Boost
                return x * (1.0f + unit(p0) * 3.0f) * (0.25f + unit(p1) * 1.25f);
            case 5: // Chorus
            case 6: // Flanger
            case 9: { // Vibrato
                const float rate = 0.15f + unit(type == 6 ? p0 : p1) * 5.5f;
                const float depth = unit(type == 6 ? p1 : p0);
                const float mix = type == 9 ? 1.0f : unit(type == 6 ? p3 : p2);
                const float feedback = type == 6 ? unit(p2) * 0.65f : 0.08f;
                const float baseMs = type == 6 ? 2.0f : (type == 9 ? 5.0f : 12.0f);
                const float spanMs = type == 6 ? 4.0f : 8.0f;
                const int lag = static_cast<int>((baseMs + spanMs * depth *
                    (0.5 + 0.5 * std::sin(s.phase))) * sampleRate / 1000.0);
                const float wet = delayed(s, lag);
                s.delay[s.delayPos] = x + wet * feedback;
                s.delayPos = (s.delayPos + 1) % kDelaySize;
                s.phase += twoPi * rate / sampleRate;
                if (s.phase >= twoPi) s.phase -= twoPi;
                return x * (1.0f - mix) + wet * mix;
            }
            case 7: { // Phaser simplificado
                const float rate = 0.1f + unit(p1) * 4.0f;
                const float a = std::clamp(0.08f + unit(p0) * 0.82f *
                    (0.5f + 0.5f * static_cast<float>(std::sin(s.phase))), 0.01f, 0.95f);
                const float wet = -a * x + s.low + a * s.previous;
                s.previous = x;
                s.low = wet;
                s.phase += twoPi * rate / sampleRate;
                if (s.phase >= twoPi) s.phase -= twoPi;
                const float mix = unit(p2);
                return x * (1.0f - mix) + wet * mix;
            }
            case 8: { // Tremolo
                const float rate = 0.5f + unit(p0) * 9.5f;
                const float depth = unit(p1);
                const float lfo = 0.5f - 0.5f * static_cast<float>(std::sin(s.phase));
                s.phase += twoPi * rate / sampleRate;
                if (s.phase >= twoPi) s.phase -= twoPi;
                return x * (1.0f - depth * lfo) * (0.5f + unit(p3) * 0.5f);
            }
            case 10: { // Delay
                const int lag = static_cast<int>((50.0f + unit(p0) * 700.0f) * sampleRate / 1000.0f);
                const float wet = delayed(s, lag);
                s.delay[s.delayPos] = x + wet * unit(p1) * 0.85f;
                s.delayPos = (s.delayPos + 1) % kDelaySize;
                const float mix = unit(p2);
                return x * (1.0f - mix) + wet * mix;
            }
            case 11: { // Reverb algorítmico compacto
                const float room = unit(p0);
                const float wet = (delayed(s, sampleRate * 31 / 1000) +
                    delayed(s, sampleRate * 43 / 1000) +
                    delayed(s, sampleRate * 53 / 1000) +
                    delayed(s, sampleRate * 61 / 1000)) * 0.25f;
                s.delay[s.delayPos] = x + wet * (0.25f + room * 0.68f);
                s.delayPos = (s.delayPos + 1) % kDelaySize;
                const float mix = unit(p1);
                return x * (1.0f - mix) + wet * mix;
            }
            case 12: { // Compressor
                const float threshold = 0.05f + unit(p0) * 0.70f;
                const float ratio = 1.0f + unit(p1) * 9.0f;
                const float attack = 1.0f / (sampleRate * (0.002f + unit(p2) * 0.0008f));
                const float release = 1.0f / (sampleRate * (0.01f + unit(p3) * 0.008f));
                const float level = std::abs(x);
                s.envelope += (level > s.envelope ? attack : release) * (level - s.envelope);
                const float compressed = s.envelope > threshold
                    ? threshold + (s.envelope - threshold) / ratio : s.envelope;
                const float gain = s.envelope > 0.0001f ? compressed / s.envelope : 1.0f;
                return x * gain;
            }
            case 13: { // Wah
                const float cutoff = 350.0f + unit(p0) * 2200.0f;
                const float alpha = std::clamp(2.0f * 3.14159265f * cutoff / sampleRate, 0.001f, 0.95f);
                s.low += alpha * (x - s.low);
                const float resonance = 0.4f + unit(p1) * 1.4f;
                return s.low + (x - s.low) * resonance;
            }
            case 14: { // EQ de três bandas simplificado
                s.low += 0.035f * (x - s.low);
                s.low2 += 0.22f * (x - s.low2);
                return s.low * (0.5f + unit(p0)) +
                    (s.low2 - s.low) * (0.5f + unit(p1)) +
                    (x - s.low2) * (0.5f + unit(p2));
            }
            case 15: { // Noise gate
                const float threshold = 0.002f + unit(p0) * 0.04f;
                const float attack = 1.0f / (sampleRate * (0.01f + unit(p1) * 0.0008f));
                const float release = 1.0f / (sampleRate * (0.02f + unit(p2) * 0.006f));
                const float target = std::abs(x) >= threshold ? 1.0f : 0.0f;
                s.gate += (target > s.gate ? attack : release) * (target - s.gate);
                return x * s.gate;
            }
            case 16: // Pitch Shifter: bypass até existir algoritmo real de mudança de altura.
                return x;
            case 17: // Looper: aguardando motor de gravação/transporte
            case 18: // Tuner: utilidade, não altera o áudio nesta etapa
            default:
                return x;
        }
    }

    std::array<NodeConfig, kMaxNodes> config_{};
    std::array<DspState, kMaxNodes> states_{};
    std::atomic<int> count_{0};
};

class InputCallback final : public oboe::AudioStreamDataCallback {
public:
    InputCallback(SampleRing& ring, std::atomic<int>& peerError, std::atomic<bool>& active)
        : ring_(ring), peerError_(peerError), active_(active) {}
    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t frames) override {
        if (peerError_.load(std::memory_order_acquire) != 0) {
            active_.store(false, std::memory_order_release);
            return oboe::DataCallbackResult::Stop;
        }
        ring_.pushInterleaved(static_cast<const float*>(audioData), frames, stream->getChannelCount());
        return oboe::DataCallbackResult::Continue;
    }
private:
    SampleRing& ring_;
    std::atomic<int>& peerError_;
    std::atomic<bool>& active_;
};

class OutputCallback final : public oboe::AudioStreamDataCallback {
public:
    OutputCallback(SampleRing& ring, DspProcessor& dsp,
                   std::atomic<int>& inputError, std::atomic<bool>& active,
                   std::atomic<uint32_t>& lastMicros, std::atomic<uint32_t>& maxMicros,
                   std::atomic<uint32_t>& callbackCount)
        : ring_(ring), dsp_(dsp), inputError_(inputError), active_(active),
          lastMicros_(lastMicros), maxMicros_(maxMicros), callbackCount_(callbackCount) {}
    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t frames) override {
        if (inputError_.load(std::memory_order_acquire) != 0) {
            std::fill_n(static_cast<float*>(audioData), frames, 0.0f);
            active_.store(false, std::memory_order_release);
            return oboe::DataCallbackResult::Stop;
        }
        auto* output = static_cast<float*>(audioData);
        const int32_t channels = stream->getChannelCount();
        if (channels < 1 || channels > 8) {
            std::fill_n(output, static_cast<size_t>(frames) * static_cast<size_t>(std::max(channels, 1)), 0.0f);
            active_.store(false, std::memory_order_release);
            return oboe::DataCallbackResult::Stop;
        }
        constexpr int32_t kChunkFrames = 256;
        std::array<float, kChunkFrames> mono{};
        const auto begin = std::chrono::steady_clock::now();
        for (int32_t offset = 0; offset < frames; offset += kChunkFrames) {
            const int32_t chunk = std::min(kChunkFrames, frames - offset);
            ring_.pop(mono.data(), chunk);
            dsp_.process(mono.data(), chunk, stream->getSampleRate());
            for (int32_t frame = 0; frame < chunk; ++frame) {
                for (int32_t channel = 0; channel < channels; ++channel) {
                    output[(offset + frame) * channels + channel] = mono[frame];
                }
            }
        }
        const auto elapsed = static_cast<uint32_t>(std::chrono::duration_cast<std::chrono::microseconds>(
            std::chrono::steady_clock::now() - begin).count());
        lastMicros_.store(elapsed, std::memory_order_relaxed);
        auto maximum = maxMicros_.load(std::memory_order_relaxed);
        while (elapsed > maximum && !maxMicros_.compare_exchange_weak(
            maximum, elapsed, std::memory_order_relaxed, std::memory_order_relaxed)) {}
        callbackCount_.fetch_add(1, std::memory_order_relaxed);
        return oboe::DataCallbackResult::Continue;
    }
private:
    SampleRing& ring_;
    DspProcessor& dsp_;
    std::atomic<int>& inputError_;
    std::atomic<bool>& active_;
    std::atomic<uint32_t>& lastMicros_;
    std::atomic<uint32_t>& maxMicros_;
    std::atomic<uint32_t>& callbackCount_;
};

class StreamErrorCallback final : public oboe::AudioStreamErrorCallback {
public:
    explicit StreamErrorCallback(std::atomic<int>& error) : error_(error) {}
    void onErrorAfterClose(oboe::AudioStream*, oboe::Result error) override {
        error_.store(static_cast<int>(error), std::memory_order_release);
    }
private:
    std::atomic<int>& error_;
};

class UsbAudioBridge {
public:
    UsbAudioBridge()
        : inputCallback_(ring_, outputError_, active_),
          outputCallback_(ring_, dsp_, inputError_, active_, lastDspMicros_, maxDspMicros_, dspCallbacks_),
          inputErrorCallback_(inputError_), outputErrorCallback_(outputError_) {}

    std::string configure(const int* ids, const float* params, const bool* enabled, int count) {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        if (active_.load(std::memory_order_acquire)) return "PARE O LOOPBACK USB ANTES DE ALTERAR A CADEIA DSP.";
        return dsp_.configure(ids, params, enabled, count);
    }

    std::string start(int32_t inputId, int32_t outputId, int32_t sampleRate) {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        stopLocked();
        if (inputId < 0 || outputId < 0) return "ERRO: IDs USB inválidos.";
        if (sampleRate < 8000 || sampleRate > 192000) return "ERRO: taxa de amostragem inválida.";
        inputError_.store(0, std::memory_order_release);
        outputError_.store(0, std::memory_order_release);
        lastDspMicros_.store(0, std::memory_order_relaxed);
        maxDspMicros_.store(0, std::memory_order_relaxed);
        dspCallbacks_.store(0, std::memory_order_relaxed);
        ring_.reset();
        dsp_.resetStates();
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
        if (inputStream_->getSampleRate() != outputStream_->getSampleRate()) {
            const int inputRate = inputStream_->getSampleRate();
            const int outputRate = outputStream_->getSampleRate();
            stopLocked();
            return "ERRO: entrada e saída USB abriram em taxas diferentes (" +
                std::to_string(inputRate) + " / " + std::to_string(outputRate) +
                " Hz). Loopback interrompido para evitar alteração de afinação/tempo.";
        }
        if (inputStream_->getChannelCount() < 1 || inputStream_->getChannelCount() > 8 ||
            outputStream_->getChannelCount() < 1 || outputStream_->getChannelCount() > 8) {
            stopLocked();
            return "ERRO: quantidade de canais USB não suportada (limite seguro: 1 a 8).";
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
            "USB AUDIO ATIVO • IN %d (%d ch) • OUT %d (%d ch) • %d Hz • mono DSP • %s/%s • %d DSP",
            inputId, inputStream_->getChannelCount(), outputId, outputStream_->getChannelCount(), inputStream_->getSampleRate(),
            inputStream_->getSharingMode() == oboe::SharingMode::Exclusive ? "exclusive" : "shared",
            outputStream_->getSharingMode() == oboe::SharingMode::Exclusive ? "exclusive" : "shared",
            dsp_.count());
        return report;
    }
    void stop() {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        stopLocked();
    }
    std::string stats() const {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        const auto inputXruns = inputStream_ && inputError_.load(std::memory_order_acquire) == 0
            ? inputStream_->getXRunCount() : oboe::ResultWithValue<int32_t>(oboe::Result::ErrorClosed);
        const auto outputXruns = outputStream_ && outputError_.load(std::memory_order_acquire) == 0
            ? outputStream_->getXRunCount() : oboe::ResultWithValue<int32_t>(oboe::Result::ErrorClosed);
        const std::string inputXrunText = inputXruns ? std::to_string(inputXruns.value()) : "n/d";
        const std::string outputXrunText = outputXruns ? std::to_string(outputXruns.value()) : "n/d";
        const int32_t inputBurst = inputStream_ ? inputStream_->getFramesPerBurst() : 0;
        const int32_t outputBurst = outputStream_ ? outputStream_->getFramesPerBurst() : 0;
        const int32_t outputBuffer = outputStream_ ? outputStream_->getBufferSizeInFrames() : 0;
        char report[448];
        std::snprintf(report, sizeof(report),
            "Ativo: %s\nDSP: %d pedais\nBuffer interno: %llu underruns / %llu overruns\nXRuns Oboe: IN %s / OUT %s\nBurst: IN %d / OUT %d frames\nBuffer saída: %d frames\nDSP callback: %u us atual / %u us pico • %u blocos\nErro entrada: %s\nErro saída: %s",
            active_.load(std::memory_order_acquire) ? "sim" : "não", dsp_.count(),
            static_cast<unsigned long long>(ring_.underruns()),
            static_cast<unsigned long long>(ring_.overruns()),
            inputXrunText.c_str(), outputXrunText.c_str(), inputBurst, outputBurst, outputBuffer,
            lastDspMicros_.load(std::memory_order_relaxed), maxDspMicros_.load(std::memory_order_relaxed),
            dspCallbacks_.load(std::memory_order_relaxed),
            inputError_.load(std::memory_order_acquire) == 0 ? "nenhum" :
                oboe::convertToText(static_cast<oboe::Result>(inputError_.load(std::memory_order_relaxed))),
            outputError_.load(std::memory_order_acquire) == 0 ? "nenhum" :
                oboe::convertToText(static_cast<oboe::Result>(outputError_.load(std::memory_order_relaxed))));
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
            ->setUsage(oboe::Usage::Game)
            ->setDataCallback(&inputCallback_)
            ->setErrorCallback(&inputErrorCallback_);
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
            ->setUsage(oboe::Usage::Game)
            ->setDataCallback(&outputCallback_)
            ->setErrorCallback(&outputErrorCallback_);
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
            if (outputError_.load(std::memory_order_acquire) == 0) outputStream_->requestStop();
            if (outputStream_->getState() != oboe::StreamState::Closed) outputStream_->close();
            outputStream_.reset();
        }
        if (inputStream_) {
            if (inputError_.load(std::memory_order_acquire) == 0) inputStream_->requestStop();
            if (inputStream_->getState() != oboe::StreamState::Closed) inputStream_->close();
            inputStream_.reset();
        }
    }
    SampleRing ring_;
    DspProcessor dsp_;
    std::atomic<int> inputError_{0}, outputError_{0};
    std::atomic<uint32_t> lastDspMicros_{0}, maxDspMicros_{0}, dspCallbacks_{0};
    InputCallback inputCallback_;
    OutputCallback outputCallback_;
    StreamErrorCallback inputErrorCallback_, outputErrorCallback_;
    std::shared_ptr<oboe::AudioStream> inputStream_, outputStream_;
    mutable std::mutex lifecycleMutex_;
    std::atomic<bool> active_{false};
};

UsbAudioBridge bridge;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_freakpedallab_mobile_NativeAudioBridge_configure(JNIEnv* env, jobject,
    jintArray effectIds, jfloatArray parameters, jbooleanArray enabled) {
    const jsize count = env->GetArrayLength(effectIds);
    if (count > kMaxNodes || env->GetArrayLength(parameters) != count * 4 ||
        env->GetArrayLength(enabled) != count) {
        return env->NewStringUTF("ERRO: configuração de cadeia inválida.");
    }
    jint ids[kMaxNodes]{};
    jfloat params[kMaxNodes * 4]{};
    jboolean flags[kMaxNodes]{};
    bool nativeEnabled[kMaxNodes]{};
    env->GetIntArrayRegion(effectIds, 0, count, ids);
    env->GetFloatArrayRegion(parameters, 0, count * 4, params);
    env->GetBooleanArrayRegion(enabled, 0, count, flags);
    for (int i = 0; i < count; ++i) nativeEnabled[i] = flags[i] == JNI_TRUE;
    const auto result = bridge.configure(ids, params, nativeEnabled, count);
    return env->NewStringUTF(result.c_str());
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
