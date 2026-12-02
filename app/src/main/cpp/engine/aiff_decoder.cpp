#include <algorithm>
#include <cmath>
#include <cstring>
#include <vector>

#include "decoder_formats.h"

namespace auralarc {

namespace {

uint32_t be32(const uint8_t *p) {
    return (static_cast<uint32_t>(p[0]) << 24) | (static_cast<uint32_t>(p[1]) << 16) |
           (static_cast<uint32_t>(p[2]) << 8) | static_cast<uint32_t>(p[3]);
}

uint16_t be16(const uint8_t *p) {
    return static_cast<uint16_t>((p[0] << 8) | p[1]);
}

double extended80(const uint8_t *p) {
    int exponent = ((p[0] & 0x7f) << 8) | p[1];
    bool negative = (p[0] & 0x80) != 0;

    uint64_t mantissa = 0;

    for (int i = 0; i < 8; i++) {
        mantissa = (mantissa << 8) | p[2 + i];
    }

    if (exponent == 0 && mantissa == 0) {
        return 0.0;
    }

    double value = std::ldexp(static_cast<double>(mantissa), exponent - 16383 - 63);

    return negative ? -value : value;
}

enum class Encoding { PcmBig, PcmLittle, Float32, Float64 };

class AiffDecoder : public Decoder {
public:
    AiffDecoder(std::unique_ptr<FdReader> reader, std::string &error) {
        reader_ = std::move(reader);

        if (!parse(error)) {
            return;
        }

        valid_ = true;
    }

    bool valid() const { return valid_; }

    uint64_t readF32(float *out, uint64_t frames) override {
        return readFrames(frames, [&](uint64_t index, double value32) {
            out[index] = static_cast<float>(value32);
        }, true);
    }

    uint64_t readS32(int32_t *out, uint64_t frames) override {
        return readFrames(frames, [&](uint64_t index, double value32) {
            double scaled = value32 * 2147483648.0;

            if (scaled >= 2147483647.0) {
                out[index] = INT32_MAX;
            } else if (scaled <= -2147483648.0) {
                out[index] = INT32_MIN;
            } else {
                out[index] = static_cast<int32_t>(scaled);
            }
        }, false);
    }

    bool seek(uint64_t frame) override {
        if (frame > info_.totalFrames) {
            return false;
        }

        position_ = frame;

        return true;
    }

private:
    bool parse(std::string &error) {
        uint8_t header[12];

        reader_->seek(0, true);

        if (reader_->read(header, 12) != 12 || memcmp(header, "FORM", 4) != 0) {
            error = "Not a valid AIFF stream";
            return false;
        }

        bool compressed = memcmp(header + 8, "AIFC", 4) == 0;

        if (!compressed && memcmp(header + 8, "AIFF", 4) != 0) {
            error = "Not a valid AIFF stream";
            return false;
        }

        bool haveComm = false;
        bool haveData = false;
        uint32_t commFrames = 0;
        int64_t pos = 12;

        while (pos + 8 <= reader_->size() && !(haveComm && haveData)) {
            uint8_t chunk[8];

            reader_->seek(pos, true);

            if (reader_->read(chunk, 8) != 8) {
                break;
            }

            uint32_t size = be32(chunk + 4);
            int64_t body = pos + 8;

            if (memcmp(chunk, "COMM", 4) == 0 && size >= 18) {
                uint8_t comm[64] = {};
                size_t take = std::min<size_t>(size, sizeof(comm));

                if (reader_->read(comm, take) != take) {
                    error = "AIFF header is incomplete";
                    return false;
                }

                info_.channels = be16(comm);
                commFrames = be32(comm + 2);
                info_.bitsPerSample = be16(comm + 6);
                info_.sampleRate = static_cast<uint32_t>(std::lround(extended80(comm + 8)));

                encoding_ = Encoding::PcmBig;
                info_.format = "AIFF";

                if (compressed) {
                    if (size < 22) {
                        error = "AIFF-C header is incomplete";
                        return false;
                    }

                    char type[5] = {};

                    memcpy(type, comm + 18, 4);

                    if (!strcmp(type, "NONE") || !strcmp(type, "twos")) {
                        encoding_ = Encoding::PcmBig;
                    } else if (!strcmp(type, "sowt")) {
                        encoding_ = Encoding::PcmLittle;
                    } else if (!strcmp(type, "fl32") || !strcmp(type, "FL32")) {
                        encoding_ = Encoding::Float32;
                        info_.floatSource = true;
                        info_.bitsPerSample = 32;
                    } else if (!strcmp(type, "fl64") || !strcmp(type, "FL64")) {
                        encoding_ = Encoding::Float64;
                        info_.floatSource = true;
                        info_.bitsPerSample = 64;
                    } else {
                        error = std::string("Unsupported AIFF-C compression: ") + type;
                        return false;
                    }

                    info_.format = "AIFF-C";
                }

                haveComm = true;
            } else if (memcmp(chunk, "SSND", 4) == 0 && size >= 8) {
                uint8_t ssnd[8];

                if (reader_->read(ssnd, 8) != 8) {
                    error = "AIFF header is incomplete";
                    return false;
                }

                uint32_t offset = be32(ssnd);

                dataStart_ = body + 8 + offset;
                dataBytes_ = size >= 8 + offset ? size - 8 - offset : 0;
                haveData = true;
            }

            pos = body + size + (size & 1);
        }

        if (!haveComm || !haveData) {
            error = "AIFF is missing its format or audio data";
            return false;
        }

        if (info_.channels == 0 || info_.sampleRate == 0 || info_.bitsPerSample == 0 ||
            info_.bitsPerSample > 64) {
            error = "AIFF format values are invalid";
            return false;
        }

        bytesPerSample_ = (info_.bitsPerSample + 7) / 8;
        frameBytes_ = static_cast<uint64_t>(bytesPerSample_) * info_.channels;

        uint64_t available = dataBytes_ / frameBytes_;

        info_.totalFrames = std::min<uint64_t>(commFrames, available);

        return true;
    }

    template <typename Store>
    uint64_t readFrames(uint64_t frames, Store store, bool) {
        if (position_ >= info_.totalFrames) {
            return 0;
        }

        frames = std::min(frames, info_.totalFrames - position_);

        const uint64_t chunkFrames = 4096;
        std::vector<uint8_t> raw(chunkFrames * frameBytes_);
        uint64_t done = 0;

        while (done < frames) {
            uint64_t want = std::min(chunkFrames, frames - done);
            size_t bytes = static_cast<size_t>(want * frameBytes_);

            reader_->seek(dataStart_ + static_cast<int64_t>((position_ + done) * frameBytes_), true);

            if (reader_->read(raw.data(), bytes) != bytes) {
                break;
            }

            uint64_t samples = want * info_.channels;

            for (uint64_t i = 0; i < samples; i++) {
                store(done * info_.channels + i, decodeSample(raw.data() + i * bytesPerSample_));
            }

            done += want;
        }

        position_ += done;

        return done;
    }

    double decodeSample(const uint8_t *p) const {
        if (encoding_ == Encoding::Float32) {
            uint32_t bits = be32(p);
            float value;

            memcpy(&value, &bits, 4);

            return static_cast<double>(value);
        }

        if (encoding_ == Encoding::Float64) {
            uint64_t bits = (static_cast<uint64_t>(be32(p)) << 32) | be32(p + 4);
            double value;

            memcpy(&value, &bits, 8);

            return value;
        }

        int64_t value = 0;

        if (encoding_ == Encoding::PcmBig) {
            for (uint32_t i = 0; i < bytesPerSample_; i++) {
                value = (value << 8) | p[i];
            }
        } else {
            for (uint32_t i = bytesPerSample_; i > 0; i--) {
                value = (value << 8) | p[i - 1];
            }
        }

        uint32_t bits = bytesPerSample_ * 8;

        if (value & (static_cast<int64_t>(1) << (bits - 1))) {
            value -= static_cast<int64_t>(1) << bits;
        }

        return static_cast<double>(value) / std::ldexp(1.0, bits - 1);
    }

    std::unique_ptr<FdReader> reader_;
    Encoding encoding_ = Encoding::PcmBig;
    int64_t dataStart_ = 0;
    uint64_t dataBytes_ = 0;
    uint32_t bytesPerSample_ = 0;
    uint64_t frameBytes_ = 0;
    uint64_t position_ = 0;
    bool valid_ = false;
};

}

std::unique_ptr<Decoder> openAiff(std::unique_ptr<FdReader> reader, std::string &error) {
    std::unique_ptr<AiffDecoder> decoder(new AiffDecoder(std::move(reader), error));

    if (!decoder->valid()) {
        return nullptr;
    }

    return decoder;
}

}
