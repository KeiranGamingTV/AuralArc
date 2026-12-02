#include "decoder_formats.h"

#include "dr_wav.h"

namespace auralarc {

namespace {

size_t onRead(void *user, void *out, size_t count) {
    return static_cast<FdReader *>(user)->read(out, count);
}

drwav_bool32 onSeek(void *user, int offset, drwav_seek_origin origin) {
    FdReader *reader = static_cast<FdReader *>(user);

    bool ok = origin == DRWAV_SEEK_END ? reader->seekFromEnd(offset)
                                       : reader->seek(offset, origin == DRWAV_SEEK_SET);

    return ok ? DRWAV_TRUE : DRWAV_FALSE;
}

drwav_bool32 onTell(void *user, drwav_int64 *cursor) {
    *cursor = static_cast<FdReader *>(user)->tell();

    return DRWAV_TRUE;
}

class WavDecoder : public Decoder {
public:
    WavDecoder(std::unique_ptr<FdReader> reader, std::string &error) {
        reader_ = std::move(reader);

        if (!drwav_init(&wav_, onRead, onSeek, onTell, reader_.get(), nullptr)) {
            error = "Not a valid WAV stream";
            return;
        }

        open_ = true;

        uint16_t tag = drwav_fmt_get_format(&wav_.fmt);

        info_.sampleRate = wav_.sampleRate;
        info_.channels = wav_.channels;
        info_.bitsPerSample = wav_.bitsPerSample;
        info_.totalFrames = wav_.totalPCMFrameCount;
        info_.floatSource = tag == DR_WAVE_FORMAT_IEEE_FLOAT;
        info_.format = "WAV";

        if (tag == DR_WAVE_FORMAT_ADPCM || tag == DR_WAVE_FORMAT_DVI_ADPCM) {
            info_.format = "WAV (ADPCM)";
        } else if (tag == DR_WAVE_FORMAT_ALAW) {
            info_.format = "WAV (A-law)";
        } else if (tag == DR_WAVE_FORMAT_MULAW) {
            info_.format = "WAV (mu-law)";
        } else if (tag == DR_WAVE_FORMAT_IEEE_FLOAT) {
            info_.format = "WAV (float)";
        }
    }

    ~WavDecoder() override {
        if (open_) {
            drwav_uninit(&wav_);
        }
    }

    bool valid() const { return open_; }

    uint64_t readF32(float *out, uint64_t frames) override {
        return drwav_read_pcm_frames_f32(&wav_, frames, out);
    }

    uint64_t readS32(int32_t *out, uint64_t frames) override {
        return drwav_read_pcm_frames_s32(&wav_, frames, out);
    }

    bool seek(uint64_t frame) override {
        return drwav_seek_to_pcm_frame(&wav_, frame) == DRWAV_TRUE;
    }

private:
    std::unique_ptr<FdReader> reader_;
    drwav wav_;
    bool open_ = false;
};

}

std::unique_ptr<Decoder> openWav(std::unique_ptr<FdReader> reader, std::string &error) {
    std::unique_ptr<WavDecoder> decoder(new WavDecoder(std::move(reader), error));

    if (!decoder->valid()) {
        return nullptr;
    }

    return decoder;
}

}
