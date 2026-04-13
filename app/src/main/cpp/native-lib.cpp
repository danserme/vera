#include <jni.h>
#include <string>
#include <vector>
#include <android/log.h>
#include "whisper.h"
#include <thread>
#include <algorithm>

#define LOG_TAG "WhisperNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT jlong JNICALL
Java_com_example_vera_WhisperLib_initContext(JNIEnv *env, jobject thiz, jstring model_path) {
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;

    struct whisper_context * ctx = whisper_init_from_file_with_params(path, cparams);
    env->ReleaseStringUTFChars(model_path, path);

    if (ctx == nullptr) {
        LOGE("Failed to initialize whisper context");
        return 0;
    }
    return reinterpret_cast<jlong>(ctx);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_vera_WhisperLib_fullTranscribe(JNIEnv *env, jobject thiz, jlong context_ptr, jfloatArray audio_data) {
    auto * ctx = reinterpret_cast<struct whisper_context *>(context_ptr);
    if (!ctx) return env->NewStringUTF("");

    jfloat *samples = env->GetFloatArrayElements(audio_data, nullptr);
    jsize len = env->GetArrayLength(audio_data);

    // Using the absolute fastest sampling settings
    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);

    // Performance Tuning
    params.n_threads = 4; // 4 is usually the sweet spot for mobile ARM big cores
    params.language = "it";
    params.translate = false;
    params.no_context = true;     // Significant speedup: don't use past audio context
    params.single_segment = true; // Significant speedup: stop after first segment
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;

    // Greedy search optimizations
    params.greedy.best_of = 1;

    LOGI("Starting transcription: threads=%d, samples=%d", params.n_threads, (int)len);

    int ret = whisper_full(ctx, params, samples, len);

    if (ret != 0) {
        LOGE("whisper_full failed with code %d", ret);
        env->ReleaseFloatArrayElements(audio_data, samples, JNI_ABORT);
        return env->NewStringUTF("");
    }

    std::string result = "";
    int n_segments = whisper_full_n_segments(ctx);
    for (int i = 0; i < n_segments; ++i) {
        const char* text = whisper_full_get_segment_text(ctx, i);
        if (text) result += text;
    }

    env->ReleaseFloatArrayElements(audio_data, samples, JNI_ABORT);

    // Basic trim
    if (!result.empty()) {
        size_t first = result.find_first_not_of(" \t\n\r");
        if (first != std::string::npos) {
            size_t last = result.find_last_not_of(" \t\n\r");
            result = result.substr(first, (last - first + 1));
        }
    }

    return env->NewStringUTF(result.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_vera_WhisperLib_freeContext(JNIEnv *env, jobject thiz, jlong context_ptr) {
    auto * ctx = reinterpret_cast<struct whisper_context *>(context_ptr);
    if (ctx != nullptr) {
        whisper_free(ctx);
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_vera_WhisperLib_getSystemInfo(JNIEnv *env, jobject thiz) {
    return env->NewStringUTF(whisper_print_system_info());
}
