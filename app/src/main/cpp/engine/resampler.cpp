#include "resampler.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <numeric>

namespace auralarc {

    namespace {

        struct Preset {
            double attenuation;
            double passEdge;
            double stopEdge;
        };

        Preset presetFor(ResampleQuality quality) {
            switch (quality) {
                case ResampleQuality::Fast:
                    return {80.0, 0.90, 1.00};
                case ResampleQuality::Balanced:
                    return {110.0, 0.94, 1.00};
                case ResampleQuality::High:
                    return {140.0, 0.96, 1.00};
                case ResampleQuality::Maximum:
                    return {150.0, 0.98, 1.00};
            }

            return {110.0, 0.94, 1.00};
        }

        double besselI0(double x) {
            double sum = 1.0;
            double term = 1.0;
            double quarter = x * x / 4.0;

            for (int k = 1; k < 200; k++) {
                term *= quarter / (static_cast<double>(k) * k);
                sum += term;

                if (term < sum * 1e-17) {
                    break;
                }
            }

            return sum;
        }

        float dot(const float *a, const float *b, size_t count) {
            float acc[8] = {0, 0, 0, 0, 0, 0, 0, 0};
            size_t i = 0;

            for (; i + 8 <= count; i += 8) {
                acc[0] += a[i] * b[i];
                acc[1] += a[i + 1] * b[i + 1];
                acc[2] += a[i + 2] * b[i + 2];
                acc[3] += a[i + 3] * b[i + 3];
                acc[4] += a[i + 4] * b[i + 4];
                acc[5] += a[i + 5] * b[i + 5];
                acc[6] += a[i + 6] * b[i + 6];
                acc[7] += a[i + 7] * b[i + 7];
            }

            for (; i < count; i++) {
                acc[0] += a[i] * b[i];
            }

            return ((acc[0] + acc[4]) + (acc[1] + acc[5])) + ((acc[2] + acc[6]) + (acc[3] + acc[7]));
        }

    }

    std::unique_ptr<Resampler> Resampler::create(uint32_t inRate, uint32_t outRate, uint32_t channels,
                                                 ResampleQuality quality, std::string &error) {
        if (inRate == 0 || outRate == 0 || channels == 0) {
            error = "Invalid resampler format";
            return nullptr;
        }

        uint32_t divisor = std::gcd(inRate, outRate);
        uint32_t phases = outRate / divisor;
        uint32_t step = inRate / divisor;

        Preset preset = presetFor(quality);

        double scale = std::min(1.0, static_cast<double>(outRate) / inRate);
        double cutoff = 0.5 * scale * (preset.passEdge + preset.stopEdge) / 2.0;
        double transition = 0.5 * scale * (preset.stopEdge - preset.passEdge);

        double width = (preset.attenuation - 8.0) / (2.285 * 2.0 * M_PI * transition);
        uint32_t halfTaps = static_cast<uint32_t>(std::ceil(width / 2.0));
        uint32_t taps = halfTaps * 2;

        if (phases > 8192 || static_cast<uint64_t>(phases) * taps > 16000000ULL) {
            error = "This sample rate conversion is too large";
            return nullptr;
        }

        double beta = 0.1102 * (preset.attenuation - 8.7);
        double beta0 = besselI0(beta);

        std::unique_ptr<Resampler> r(new Resampler());

        r->inRate_ = inRate;
        r->outRate_ = outRate;
        r->channels_ = channels;
        r->phases_ = phases;
        r->step_ = step;
        r->taps_ = taps;
        r->halfTaps_ = halfTaps;
        r->coefficients_.resize(static_cast<size_t>(phases) * taps);

        std::vector<double> row(taps);

        for (uint32_t p = 0; p < phases; p++) {
            double sum = 0.0;

            for (uint32_t k = 0; k < taps; k++) {
                double tau = static_cast<double>(halfTaps) - 1.0 - static_cast<double>(k) +
                             static_cast<double>(p) / phases;

                double x = 2.0 * cutoff * tau;
                double sinc = std::fabs(x) < 1e-12 ? 1.0 : std::sin(M_PI * x) / (M_PI * x);

                double ratio = tau / halfTaps;
                double inside = 1.0 - ratio * ratio;
                double window = inside > 0.0 ? besselI0(beta * std::sqrt(inside)) / beta0 : 0.0;

                row[k] = 2.0 * cutoff * sinc * window;
                sum += row[k];
            }

            float *dest = r->coefficients_.data() + static_cast<size_t>(p) * taps;

            for (uint32_t k = 0; k < taps; k++) {
                dest[k] = static_cast<float>(row[k] / sum);
            }
        }

        r->buffers_.resize(channels);
        r->reset();

        return r;
    }

    void Resampler::reset() {
        for (auto &buffer : buffers_) {
            buffer.assign(halfTaps_ - 1, 0.0f);
        }

        base_ = -static_cast<int64_t>(halfTaps_ - 1);
        outputIndex_ = 0;
        totalInput_ = 0;
        finished_ = false;
    }

    uint64_t Resampler::expectedOutputFrames(uint64_t inputFrames) const {
        return (inputFrames * phases_ + step_ - 1) / step_;
    }

    void Resampler::push(const float *in, size_t frames) {
        if (finished_ || frames == 0) {
            return;
        }

        for (uint32_t c = 0; c < channels_; c++) {
            std::vector<float> &buffer = buffers_[c];
            size_t old = buffer.size();

            buffer.resize(old + frames);

            float *dest = buffer.data() + old;

            for (size_t f = 0; f < frames; f++) {
                dest[f] = in[f * channels_ + c];
            }
        }

        totalInput_ += frames;
    }

    void Resampler::finish() {
        if (finished_) {
            return;
        }

        for (auto &buffer : buffers_) {
            buffer.resize(buffer.size() + halfTaps_, 0.0f);
        }

        finished_ = true;
    }

    void Resampler::compact() {
        uint64_t pos = outputIndex_ * step_;
        int64_t first = static_cast<int64_t>(pos / phases_) - static_cast<int64_t>(halfTaps_) + 1;
        int64_t drop = first - base_;

        if (drop < 4096) {
            return;
        }

        for (auto &buffer : buffers_) {
            buffer.erase(buffer.begin(), buffer.begin() + drop);
        }

        base_ += drop;
    }

    size_t Resampler::pull(float *out, size_t maxFrames) {
        size_t written = 0;
        int64_t available = base_ + static_cast<int64_t>(buffers_[0].size()) - 1;

        while (written < maxFrames) {
            uint64_t pos = outputIndex_ * step_;
            int64_t i = static_cast<int64_t>(pos / phases_);
            uint32_t phase = static_cast<uint32_t>(pos % phases_);

            if (finished_ && static_cast<uint64_t>(i) >= totalInput_) {
                break;
            }

            if (i + static_cast<int64_t>(halfTaps_) > available) {
                break;
            }

            size_t offset = static_cast<size_t>(i - static_cast<int64_t>(halfTaps_) + 1 - base_);
            const float *coefficients = coefficients_.data() + static_cast<size_t>(phase) * taps_;

            for (uint32_t c = 0; c < channels_; c++) {
                out[written * channels_ + c] = dot(buffers_[c].data() + offset, coefficients, taps_);
            }

            written++;
            outputIndex_++;
        }

        compact();

        return written;
    }

}