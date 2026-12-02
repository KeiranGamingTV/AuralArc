#include "decoder_formats.h"

#include <cstring>

#include "dr_flac.h"

namespace auralarc {

namespace {

struct FlacContext {
    FdReader *reader = nullptr;
    uint8_t md5[16] = {};
    bool hasMd5 = false;
};

size_t onRead(void *user, void *out, size_t count) {
    return static_cast<FlacContext *>(user)->reader->read(out, count);
}

drflac_bool32 onSeek(void *user, int offset, drflac_seek_origin origin) {
    FdReader *reader = static_cast<FlacContext *>(user)->reader;

    bool ok = origin == DRFLAC_SEEK_END ? reader->seekFromEnd(offset)
                                        : reader->seek(offset, origin == DRFLAC_SEEK_SET);

    return ok ? DRFLAC_TRUE : DRFLAC_FALSE;
}

drflac_bool32 onTell(void *user, drflac_int64 *cursor) {
    *cursor = static_cast<FlacContext *>(user)->reader->tell();

    return DRFLAC_TRUE;
}

void onMeta(void *user, drflac_metadata *meta) {
    if (meta->type != DRFLAC_METADATA_BLOCK_TYPE_STREAMINFO) {
        return;
    }

    FlacContext *context = static_cast<FlacContext *>(user);

    memcpy(context->md5, meta->data.streaminfo.md5, 16);

    for (int i = 0; i < 16; i++) {
        if (context->md5[i] != 0) {
            context->hasMd5 = true;
            break;
        }
    }
}

class FlacDecoder : public Decoder {
public:
    FlacDecoder(std::unique_ptr<FdReader> reader, std::string &error) {
        reader_ = std::move(reader);
        context_.reader = reader_.get();

        flac_ = drflac_open_with_metadata(
            onRead, onSeek, onTell, onMeta, &context_, nullptr);

        if (flac_ == nullptr) {
            error = "Not a valid FLAC stream";
            return;
        }

        info_.sampleRate = flac_->sampleRate;
        info_.channels = flac_->channels;
        info_.bitsPerSample = flac_->bitsPerSample;
        info_.totalFrames = flac_->totalPCMFrameCount;
        info_.format = "FLAC";
    }

    ~FlacDecoder() override {
        if (flac_ != nullptr) {
            drflac_close(flac_);
        }
    }

    bool valid() const { return flac_ != nullptr; }

    uint64_t readF32(float *out, uint64_t frames) override {
        return drflac_read_pcm_frames_f32(flac_, frames, out);
    }

    uint64_t readS32(int32_t *out, uint64_t frames) override {
        return drflac_read_pcm_frames_s32(flac_, frames, out);
    }

    bool seek(uint64_t frame) override {
        return drflac_seek_to_pcm_frame(flac_, frame) == DRFLAC_TRUE;
    }

    bool hasChecksum() const override { return context_.hasMd5; }

    const uint8_t *checksum() const override { return context_.md5; }

private:
    std::unique_ptr<FdReader> reader_;
    FlacContext context_;
    drflac *flac_ = nullptr;
};

}

std::unique_ptr<Decoder> openFlac(std::unique_ptr<FdReader> reader, std::string &error) {
    std::unique_ptr<FlacDecoder> decoder(new FlacDecoder(std::move(reader), error));

    if (!decoder->valid()) {
        return nullptr;
    }

    return decoder;
}

}
