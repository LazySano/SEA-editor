#include "whisper.h"
#include <jni.h>
#include <string>
#include <vector>

#define JNI_METHOD(name) Java_com_subtitleedit_android_ui_editor_SeaSpeech_##name

extern "C" JNIEXPORT jlong JNICALL JNI_METHOD(open)(JNIEnv *env, jobject, jstring file) {
    auto cfg = whisper_context_default_params();
    cfg.use_gpu = false;
    auto path = env->GetStringUTFChars(file, nullptr);
    if (!path) return 0;
    auto ctx = whisper_init_from_file_with_params(path, cfg);
    env->ReleaseStringUTFChars(file, path);
    return reinterpret_cast<jlong>(ctx);
}

extern "C" JNIEXPORT void JNICALL JNI_METHOD(close)(JNIEnv *, jobject, jlong handle) {
    whisper_free(reinterpret_cast<whisper_context *>(handle));
}

extern "C" JNIEXPORT jbyteArray JNICALL JNI_METHOD(decode)(
        JNIEnv *env, jobject, jlong handle, jfloatArray pcm, jint count, jstring language) {
    auto ctx = reinterpret_cast<whisper_context *>(handle);
    if (!ctx || count < 1 || count > env->GetArrayLength(pcm)) return nullptr;
    std::vector<float> samples(count);
    env->GetFloatArrayRegion(pcm, 0, count, samples.data());
    auto lang = env->GetStringUTFChars(language, nullptr);
    if (!lang) return nullptr;
    auto p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.language = lang;
    p.n_threads = 3;
    p.greedy.best_of = 1;
    p.temperature_inc = 0;
    p.no_context = true;
    p.suppress_nst = true;
    p.print_progress = p.print_realtime = p.print_timestamps = false;
    p.token_timestamps = true;
    p.max_len = 56;
    p.split_on_word = true;
    int rc = whisper_full(ctx, p, samples.data(), count);
    env->ReleaseStringUTFChars(language, lang);
    if (rc != 0) return nullptr;
    std::string result;
    for (int i = 0; i < whisper_full_n_segments(ctx); ++i) {
        auto text = std::string(whisper_full_get_segment_text(ctx, i));
        for (char &c : text) if (c == '\n' || c == '\r') c = ' ';
        result += std::to_string(10 * whisper_full_get_segment_t0(ctx, i)) + "|" +
                  std::to_string(10 * whisper_full_get_segment_t1(ctx, i)) + "|" + text + "\n";
    }
    auto bytes = env->NewByteArray(result.size());
    if (bytes) env->SetByteArrayRegion(bytes, 0, result.size(), reinterpret_cast<const jbyte *>(result.data()));
    return bytes;
}
