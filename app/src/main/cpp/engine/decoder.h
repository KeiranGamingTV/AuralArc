#pragma once

#include <cstdint>
#include <memory>
#include <string>

namespace auralarc {

struct StreamInfo {
    uint32_t sampleRate = 0;
    uint32_t channels = 0;
    uint32_t bitsPerSample = 0;
    uint64_t totalFrames = 0;
    bool floatSource = false;
    std::string format;
};

class Decoder {
public:
    virtual ~Decoder() = default;

    const StreamInfo &info() const { return info_; }

    virtual uint64_t readF32(float *out, uint64_t frames) = 0;

    virtual uint64_t readS32(int32_t *out, uint64_t frames) = 0;

    virtual bool seek(uint64_t frame) = 0;

    virtual bool hasChecksum() const { return false; }

    virtual const uint8_t *checksum() const { return nullptr; }

protected:
    StreamInfo info_;
};

std::unique_ptr<Decoder> openDecoder(int fd, std::string &error);

std::string runDecodeCheck(int fd);

}
