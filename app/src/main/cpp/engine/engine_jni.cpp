#include <jni.h>
#include <android/log.h>

#define LOG_TAG "AuralArcEngine"

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeVersion(
        JNIEnv *env,
        jobject) {
    return env->NewStringUTF("0.1");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_keiranhaas_auralarc_audio_NativeAudioEngine_nativeAbi(
        JNIEnv *env,
        jobject) {
#if defined(__aarch64__)
    return env->NewStringUTF("arm64-v8a");
#else
    return env->NewStringUTF("unsupported");
#endif
}