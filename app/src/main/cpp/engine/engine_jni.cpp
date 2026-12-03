#include <jni.h>

#include <memory>
#include <string>

#include "decoder.h"
#include "resampler.h"

namespace {

std::string lastError;

jstring toJString(JNIEnv *env, const std::string &text) {
    return env->NewStringUTF(text.c_str());
}

auralarc::Decoder *fromHandle(jlong handle) {
    return reinterpret_cast<auralarc::Decoder *>(handle);
}

}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeVersion(JNIEnv *env, jobject) {
    return env->NewStringUTF("0.3");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeAbi(JNIEnv *env, jobject) {
#if defined(__aarch64__)
    return env->NewStringUTF("arm64-v8a");
#else
    return env->NewStringUTF("unsupported");
#endif
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeRunDecodeCheck(
        JNIEnv *env, jobject, jint fd) {
    return toJString(env, auralarc::runDecodeCheck(fd));
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeRunResamplerCheck(
        JNIEnv *env, jobject) {
    return toJString(env, auralarc::runResamplerCheck());
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeOpen(JNIEnv *, jobject, jint fd) {
    lastError.clear();

    std::unique_ptr<auralarc::Decoder> decoder = auralarc::openDecoder(fd, lastError);

    return reinterpret_cast<jlong>(decoder.release());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeLastError(JNIEnv *env, jobject) {
    return toJString(env, lastError);
}

extern "C" JNIEXPORT jlongArray JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeInfo(
        JNIEnv *env, jobject, jlong handle) {
    const auralarc::StreamInfo &info = fromHandle(handle)->info();

    jlong values[5] = {
        static_cast<jlong>(info.sampleRate),
        static_cast<jlong>(info.channels),
        static_cast<jlong>(info.bitsPerSample),
        static_cast<jlong>(info.totalFrames),
        info.floatSource ? 1 : 0};

    jlongArray result = env->NewLongArray(5);

    env->SetLongArrayRegion(result, 0, 5, values);

    return result;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeFormat(
        JNIEnv *env, jobject, jlong handle) {
    return toJString(env, fromHandle(handle)->info().format);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeRead(
        JNIEnv *env, jobject, jlong handle, jfloatArray out, jint frames) {
    jfloat *buffer = env->GetFloatArrayElements(out, nullptr);

    uint64_t got = fromHandle(handle)->readF32(buffer, static_cast<uint64_t>(frames));

    env->ReleaseFloatArrayElements(out, buffer, 0);

    return static_cast<jint>(got);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeSeek(
        JNIEnv *, jobject, jlong handle, jlong frame) {
    return fromHandle(handle)->seek(static_cast<uint64_t>(frame)) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeClose(JNIEnv *, jobject, jlong handle) {
    delete fromHandle(handle);
}
