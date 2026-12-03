#pragma once

#include <cstddef>
#include <cstdint>
#include <memory>
#include <string>
#include <vector>

namespace auralarc {

    enum class ResampleQuality {
        Fast = 0,
        Balanced = 1,
        High = 2,
        Maximum = 3
    };

    class Resampler {
    public:
        static std::unique_ptr<Resampler> create(uint32_t inRate, uint32_t outRate, uint32_t channels,
                                                 ResampleQuality quality, std::string &error);

        void push(const float *in, size_t frames);

        void finish();

        size_t pull(float *out, size_t maxFrames);

        void reset();

        uint64_t expectedOutputFrames(uint64_t inputFrames) const;

        uint32_t taps() const { return taps_; }

        uint32_t phases() const { return phases_; }

    private:
        Resampler() = default;

        void compact();

        uint32_t inRate_ = 0;
        uint32_t outRate_ = 0;
        uint32_t channels_ = 0;
        uint32_t phases_ = 0;
        uint32_t step_ = 0;
        uint32_t taps_ = 0;
        uint32_t halfTaps_ = 0;

        std::vector<float> coefficients_;
        std::vector<std::vector<float>> buffers_;

        int64_t base_ = 0;
        uint64_t outputIndex_ = 0;
        uint64_t totalInput_ = 0;
        bool finished_ = false;
    };

    std::string runResamplerCheck();

}