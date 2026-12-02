#pragma once

#include <cstddef>
#include <cstdint>

namespace auralarc {

class Md5 {
public:
    Md5();

    void update(const uint8_t *data, size_t size);

    void finish(uint8_t out[16]);

private:
    void block(const uint8_t *chunk);

    uint32_t state_[4];
    uint64_t length_ = 0;
    uint8_t buffer_[64];
    size_t used_ = 0;
};

}
