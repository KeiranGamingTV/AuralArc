#pragma once

#include <cerrno>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <algorithm>
#include <vector>
#include <sys/stat.h>
#include <unistd.h>

namespace auralarc {

class FdReader {
public:
    explicit FdReader(int fd) {
        fd_ = dup(fd);

        struct stat st;

        if (fd_ >= 0 && fstat(fd_, &st) == 0 && S_ISREG(st.st_mode)) {
            size_ = st.st_size;
            ok_ = true;
        }

        buf_.resize(kBufferSize);
    }

    ~FdReader() {
        if (fd_ >= 0) {
            close(fd_);
        }
    }

    FdReader(const FdReader &) = delete;

    FdReader &operator=(const FdReader &) = delete;

    bool ok() const { return ok_; }

    int64_t size() const { return size_; }

    int64_t tell() const { return pos_; }

    bool seek(int64_t offset, bool fromStart) {
        int64_t target = fromStart ? offset : pos_ + offset;

        if (target < 0) {
            return false;
        }

        pos_ = target;

        return true;
    }

    bool seekFromEnd(int64_t offset) {
        return seek(size_ + offset, true);
    }

    size_t read(void *out, size_t count) {
        uint8_t *dst = static_cast<uint8_t *>(out);
        size_t done = 0;

        while (done < count && pos_ < size_) {
            if (pos_ >= bufStart_ && pos_ < bufStart_ + static_cast<int64_t>(bufLen_)) {
                size_t offset = static_cast<size_t>(pos_ - bufStart_);
                size_t chunk = std::min(bufLen_ - offset, count - done);

                memcpy(dst + done, buf_.data() + offset, chunk);

                pos_ += chunk;
                done += chunk;

                continue;
            }

            size_t want = count - done;

            if (want >= kBufferSize) {
                ssize_t got = readAt(dst + done, want, pos_);

                if (got <= 0) {
                    break;
                }

                pos_ += got;
                done += static_cast<size_t>(got);

                continue;
            }

            ssize_t got = readAt(buf_.data(), kBufferSize, pos_);

            if (got <= 0) {
                break;
            }

            bufStart_ = pos_;
            bufLen_ = static_cast<size_t>(got);
        }

        return done;
    }

private:
    static constexpr size_t kBufferSize = 65536;

    ssize_t readAt(void *out, size_t count, int64_t position) {
        ssize_t got;

        do {
            got = pread(fd_, out, count, position);
        } while (got < 0 && errno == EINTR);

        return got;
    }

    int fd_ = -1;
    bool ok_ = false;
    int64_t size_ = 0;
    int64_t pos_ = 0;
    int64_t bufStart_ = 0;
    size_t bufLen_ = 0;
    std::vector<uint8_t> buf_;
};

}
