#include "decoder.h"

#include <chrono>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstring>
#include <vector>

#include "decoder_formats.h"
#include "md5.h"

namespace auralarc {

std::unique_ptr<Decoder> openDecoder(int fd, std::string &error) {
    std::unique_ptr<FdReader> reader(new FdReader(fd));

    if (!reader->ok()) {
        error = "The file can't be read directly (not a seekable file)";
        return nullptr;
    }

    uint8_t head[12] = {};
    size_t got = reader->read(head, sizeof(head));

    reader->seek(0, true);

    if (got < 4) {
        error = "The file is too small to be audio";
        return nullptr;
    }

    if (!memcmp(head, "fLaC", 4) || !memcmp(head, "ID3", 3)) {
        return openFlac(std::move(reader), error);
    }

    if (got >= 12 && (!memcmp(head, "RIFF", 4) || !memcmp(head, "RF64", 4))) {
        return openWav(std::move(reader), error);
    }

    if (got >= 12 && !memcmp(head, "FORM", 4)) {
        return openAiff(std::move(reader), error);
    }

    error = "Unsupported file type";

    return nullptr;
}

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

std::string hex(const uint8_t *data, size_t size) {
    std::string out;
    char pair[3];

    for (size_t i = 0; i < size; i++) {
        snprintf(pair, sizeof(pair), "%02x", data[i]);
        out += pair;
    }

    return out;
}

double seconds(std::chrono::steady_clock::time_point start) {
    return std::chrono::duration<double>(std::chrono::steady_clock::now() - start).count();
}

bool sameFloats(const std::vector<float> &a, const std::vector<float> &b, size_t count) {
    return a.size() >= count && b.size() >= count &&
           memcmp(a.data(), b.data(), count * sizeof(float)) == 0;
}

}

std::string runDecodeCheck(int fd) {
    std::string error;
    std::unique_ptr<Decoder> decoder = openDecoder(fd, error);

    if (!decoder) {
        return "RESULT: FAIL\nOpen: " + error + "\n";
    }

    const StreamInfo &info = decoder->info();
    const size_t channels = info.channels;
    const uint64_t chunk = 8192;

    std::string report;
    bool failed = false;

    report += format("Format: %s\n", info.format.c_str());
    report += format("Sample rate: %u Hz\n", info.sampleRate);
    report += format("Channels: %u\n", info.channels);
    report += format("Bit depth: %u%s\n", info.bitsPerSample, info.floatSource ? " (float)" : "");
    report += format("Frames (header): %llu\n", static_cast<unsigned long long>(info.totalFrames));

    if (info.totalFrames > 0 && info.sampleRate > 0) {
        report += format("Duration: %.3f s\n", static_cast<double>(info.totalFrames) / info.sampleRate);
    }

    uint64_t intFrames = 0;
    std::string md5Line;

    {
        std::vector<int32_t> buffer(chunk * channels);
        std::vector<uint8_t> bytes;
        Md5 md5;
        uint32_t width = (info.bitsPerSample + 7) / 8;
        uint32_t shift = 32 - info.bitsPerSample;

        auto start = std::chrono::steady_clock::now();

        while (true) {
            uint64_t got = decoder->readS32(buffer.data(), chunk);

            if (got == 0) {
                break;
            }

            intFrames += got;

            if (decoder->hasChecksum() && info.bitsPerSample >= 1 && info.bitsPerSample <= 32) {
                bytes.clear();

                for (uint64_t i = 0; i < got * channels; i++) {
                    int32_t value = buffer[i] >> shift;

                    for (uint32_t b = 0; b < width; b++) {
                        bytes.push_back(static_cast<uint8_t>(value >> (8 * b)));
                    }
                }

                md5.update(bytes.data(), bytes.size());
            }
        }

        report += format("Integer decode: %llu frames in %.0f ms\n",
                         static_cast<unsigned long long>(intFrames), seconds(start) * 1000.0);

        if (decoder->hasChecksum()) {
            uint8_t computed[16];

            md5.finish(computed);

            bool match = memcmp(computed, decoder->checksum(), 16) == 0;

            md5Line = match ? "Checksum: MATCH (bit-exact)" : "Checksum: MISMATCH";

            if (!match) {
                failed = true;
                md5Line += "\n  stored:   " + hex(decoder->checksum(), 16) +
                           "\n  computed: " + hex(computed, 16);
            }
        } else if (info.format == "FLAC") {
            md5Line = "Checksum: not stored in this file";
        } else {
            md5Line = "Checksum: not available for this format";
        }
    }

    report += md5Line + "\n";

    if (info.totalFrames > 0 && intFrames != info.totalFrames) {
        failed = true;
        report += format("Length: decoded %llu of %llu frames\n",
                         static_cast<unsigned long long>(intFrames),
                         static_cast<unsigned long long>(info.totalFrames));
    }

    if (intFrames == 0) {
        failed = true;
        report += "Length: no audio frames could be decoded\n";
    }

    const uint64_t total = intFrames;
    const uint64_t windowFrames = 1024;
    const uint64_t middle = total / 2;

    std::vector<float> firstWindow;
    std::vector<float> middleWindow;

    uint64_t floatFrames = 0;
    uint64_t badSamples = 0;
    double peak = 0.0;

    if (!decoder->seek(0)) {
        failed = true;
        report += "Seek: could not rewind\n";
    } else {
        std::vector<float> buffer(chunk * channels);
        auto start = std::chrono::steady_clock::now();

        while (true) {
            uint64_t got = decoder->readF32(buffer.data(), chunk);

            if (got == 0) {
                break;
            }

            for (uint64_t i = 0; i < got * channels; i++) {
                float value = buffer[i];

                if (!std::isfinite(value)) {
                    badSamples++;
                    continue;
                }

                double magnitude = std::fabs(static_cast<double>(value));

                if (magnitude > peak) {
                    peak = magnitude;
                }
            }

            for (uint64_t f = 0; f < got; f++) {
                uint64_t index = floatFrames + f;

                if (index < windowFrames) {
                    firstWindow.insert(firstWindow.end(), buffer.begin() + f * channels,
                                       buffer.begin() + (f + 1) * channels);
                }

                if (index >= middle && index < middle + windowFrames) {
                    middleWindow.insert(middleWindow.end(), buffer.begin() + f * channels,
                                        buffer.begin() + (f + 1) * channels);
                }
            }

            floatFrames += got;
        }

        double elapsed = seconds(start);
        double audioSeconds = info.sampleRate > 0
                                  ? static_cast<double>(floatFrames) / info.sampleRate
                                  : 0.0;

        report += format("Float decode: %llu frames in %.0f ms",
                         static_cast<unsigned long long>(floatFrames), elapsed * 1000.0);

        if (elapsed > 0.0 && audioSeconds > 0.0) {
            report += format(" (%.0fx realtime)", audioSeconds / elapsed);
        }

        report += "\n";

        if (peak > 0.0) {
            report += format("Peak: %.2f dBFS\n", 20.0 * std::log10(peak));
        } else {
            report += "Peak: silence\n";
        }

        if (badSamples > 0) {
            failed = true;
            report += format("Invalid samples (NaN/Inf): %llu\n",
                             static_cast<unsigned long long>(badSamples));
        }

        if (floatFrames != intFrames) {
            failed = true;
            report += "Length: integer and float decodes disagree\n";
        }
    }

    auto seekCheck = [&](const char *name, uint64_t target, const std::vector<float> &expected,
                         uint64_t expectFrames) {
        if (total == 0) {
            return;
        }

        if (!decoder->seek(target)) {
            failed = true;
            report += format("Seek %s: FAIL (seek rejected)\n", name);
            return;
        }

        std::vector<float> buffer(windowFrames * channels);
        uint64_t got = decoder->readF32(buffer.data(), windowFrames);

        bool ok = got == expectFrames && sameFloats(buffer, expected, got * channels);

        if (!ok) {
            failed = true;
        }

        report += format("Seek %s: %s\n", name, ok ? "OK" : "FAIL");
    };

    seekCheck("to start", 0, firstWindow, std::min<uint64_t>(windowFrames, total));
    seekCheck("to middle", middle, middleWindow, std::min<uint64_t>(windowFrames, total - middle));

    if (total > 0) {
        uint64_t nearEnd = total > 512 ? total - 512 : 0;

        if (!decoder->seek(nearEnd)) {
            failed = true;
            report += "Seek near end: FAIL (seek rejected)\n";
        } else {
            std::vector<float> buffer(windowFrames * channels);
            uint64_t got = decoder->readF32(buffer.data(), windowFrames);
            bool ok = got == total - nearEnd;

            if (!ok) {
                failed = true;
            }

            report += format("Seek near end: %s\n", ok ? "OK" : "FAIL");
        }
    }

    return std::string(failed ? "RESULT: FAIL\n" : "RESULT: PASS\n") + report;
}

}
