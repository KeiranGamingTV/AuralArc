#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstring>
#include <vector>

#include "resampler.h"

namespace auralarc {

    namespace {

        std::string format(const char *fmt, ...) __attribute__((format(printf, 1, 2)));

        std::string format(const char *fmt, ...) {
            char text[512];
            va_list args;

            va_start(args, fmt);
            vsnprintf(text, sizeof(text), fmt, args);
            va_end(args);

            return text;
        }

        std::vector<float> makeSignal(uint32_t rate, uint64_t frames) {
            std::vector<float> signal(frames * 2);
            const double freqs[4] = {1000.0, 5000.0, 10000.0, 15000.0};

            for (uint64_t n = 0; n < frames; n++) {
                double t = static_cast<double>(n) / rate;
                double left = 0.0;
                double right = 0.0;

                for (int k = 0; k < 4; k++) {
                    left += 0.2 * std::sin(2.0 * M_PI * freqs[k] * t);
                    right += 0.2 * std::sin(2.0 * M_PI * freqs[k] * t + 0.7 * (k + 1));
                }

                signal[n * 2] = static_cast<float>(left);
                signal[n * 2 + 1] = static_cast<float>(right);
            }

            return signal;
        }

        bool convert(uint32_t inRate, uint32_t outRate, ResampleQuality quality,
                     const std::vector<float> &input, size_t chunk, std::vector<float> &output) {
            std::string error;
            std::unique_ptr<Resampler> resampler = Resampler::create(inRate, outRate, 2, quality, error);

            if (!resampler) {
                return false;
            }

            uint64_t frames = input.size() / 2;
            std::vector<float> block(777 * 2);

            output.clear();

            auto drain = [&]() {
                while (true) {
                    size_t got = resampler->pull(block.data(), 777);

                    if (got == 0) {
                        break;
                    }

                    output.insert(output.end(), block.begin(), block.begin() + got * 2);
                }
            };

            for (uint64_t pos = 0; pos < frames; pos += chunk) {
                size_t count = static_cast<size_t>(std::min<uint64_t>(chunk, frames - pos));

                resampler->push(input.data() + pos * 2, count);
                drain();
            }

            resampler->finish();
            drain();

            return true;
        }

        double residualDb(const std::vector<float> &a, const std::vector<float> &b, size_t skipFrames) {
            size_t frames = std::min(a.size(), b.size()) / 2;
            double signal = 0.0;
            double error = 0.0;

            for (size_t n = skipFrames; n + skipFrames < frames; n++) {
                for (int c = 0; c < 2; c++) {
                    double x = a[n * 2 + c];
                    double d = x - b[n * 2 + c];

                    signal += x * x;
                    error += d * d;
                }
            }

            if (signal <= 0.0) {
                return 0.0;
            }

            return 10.0 * std::log10(error / signal + 1e-30);
        }

    }

    std::string runResamplerCheck() {
        const char *names[4] = {"Fast", "Balanced", "High", "Maximum"};
        const double limits[4] = {-85.0, -110.0, -115.0, -115.0};

        std::string report;
        bool failed = false;

        std::vector<float> signal = makeSignal(44100, 88200);

        for (int q = 0; q < 4; q++) {
            ResampleQuality quality = static_cast<ResampleQuality>(q);
            std::string error;
            std::unique_ptr<Resampler> probe = Resampler::create(44100, 192000, 2, quality, error);

            report += format("%s\n", names[q]);

            if (!probe) {
                failed = true;
                report += "  could not create: " + error + "\n";
                continue;
            }

            std::vector<float> up;
            std::vector<float> back;

            bool ok = convert(44100, 96000, quality, signal, 1000, up) &&
                      convert(96000, 44100, quality, up, 1000, back);

            double residual = ok ? residualDb(signal, back, 4000) : 0.0;
            bool roundTrip = ok && up.size() == static_cast<size_t>(88200ULL * 96000 / 44100) * 2 &&
                             residual <= limits[q];

            if (!roundTrip) {
                failed = true;
            }

            report += format("  Round trip 44.1k > 96k > 44.1k: %.1f dB %s\n", residual,
                             roundTrip ? "OK" : "FAIL");

            std::vector<float> odd = makeSignal(44100, 88237);
            std::vector<float> converted;

            convert(44100, 48000, quality, odd, 1000, converted);

            std::unique_ptr<Resampler> lengthProbe =
                    Resampler::create(44100, 48000, 2, quality, error);
            uint64_t expected = lengthProbe->expectedOutputFrames(88237);
            bool lengthOk = converted.size() == expected * 2;

            if (!lengthOk) {
                failed = true;
            }

            report += format("  Length 44.1k > 48k: %llu of %llu frames %s\n",
                             static_cast<unsigned long long>(converted.size() / 2),
                             static_cast<unsigned long long>(expected), lengthOk ? "OK" : "FAIL");

            std::vector<float> chunked;
            std::vector<float> whole;

            convert(44100, 48000, quality, odd, 313, chunked);
            convert(44100, 48000, quality, odd, 88237, whole);

            bool same = chunked.size() == whole.size() &&
                        memcmp(chunked.data(), whole.data(), whole.size() * sizeof(float)) == 0;

            if (!same) {
                failed = true;
            }

            report += format("  Streaming matches one-shot: %s\n", same ? "OK" : "FAIL");

            std::vector<float> dc(44100 * 2, 0.5f);
            std::vector<float> dcOut;

            convert(44100, 48000, quality, dc, 1000, dcOut);

            double worst = 0.0;

            for (size_t n = 4000; n + 4000 < dcOut.size() / 2; n++) {
                worst = std::max(worst, std::fabs(static_cast<double>(dcOut[n * 2]) - 0.5));
            }

            bool dcOk = worst < 1e-6;

            if (!dcOk) {
                failed = true;
            }

            report += format("  DC gain error: %.2e %s\n", worst, dcOk ? "OK" : "FAIL");

            std::vector<float> speedInput = makeSignal(44100, 44100 * 5);
            std::vector<float> speedOutput;

            auto start = std::chrono::steady_clock::now();

            convert(44100, 192000, quality, speedInput, 4096, speedOutput);

            double elapsed =
                    std::chrono::duration<double>(std::chrono::steady_clock::now() - start).count();

            double factor = elapsed > 0.0 ? 5.0 / elapsed : 0.0;

            report += format("  Speed 44.1k > 192k: %.0f ms for 5 s (%.1fx realtime, %.0f taps)\n",
                             elapsed * 1000.0, factor, static_cast<double>(probe->taps()));

            if (factor < 1.0) {
                failed = true;
            }
        }

        return std::string(failed ? "RESULT: FAIL\n" : "RESULT: PASS\n") + report;
    }

}