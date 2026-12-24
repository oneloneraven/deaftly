#include <android/asset_manager_jni.h>
#include <jni.h>

#include <memory>
#include <string>
#include <vector>

#include "jni_strings.h"
#include "native_guard.h"
#include "ppocr_engine.h"

namespace {

constexpr jint kFailed = -1;
constexpr jint kMaxSide = 16384;
constexpr int64_t kMaxPixels = 40'000'000;

LiveEngines<ppocr::Engine> engines;

jlong create(JNIEnv* env, jobject assetManager, jstring modelDirectory, jint detSide, jint threads, jboolean fp16) {
    if (assetManager == nullptr || modelDirectory == nullptr) return 0;
    const std::string models = toUtf8(env, modelDirectory) + "/";
    ppocr::Config config;
    config.detParam = models + "ppocrv5_mobile_det.param";
    config.detBin = models + "ppocrv5_mobile_det.bin";
    config.recParam = models + "ppocrv5_latin_rec.param";
    config.recBin = models + "ppocrv5_latin_rec.bin";
    config.dictPath = models + "ppocrv5_latin_dict.txt";
    config.detSide = detSide;
    config.threads = threads;
    config.fp16 = fp16;
    auto created = std::make_unique<ppocr::Engine>();
    if (!created->load(AAssetManager_fromJava(env, assetManager), config)) return 0;
    return engines.add(std::move(created));
}

jint recognise(JNIEnv* env, jlong handle, jobject pixels, jintArray shape) {
    ppocr::Engine* engine = engines.find(handle);
    if (engine == nullptr || pixels == nullptr || shape == nullptr || env->GetArrayLength(shape) != 4) return kFailed;
    jint values[4];
    env->GetIntArrayRegion(shape, 0, 4, values);
    const auto [width, height, strideBytes, rotation] = values;
    const auto* data = static_cast<const uint8_t*>(env->GetDirectBufferAddress(pixels));
    if (!data) return kFailed;
    const int64_t capacity = env->GetDirectBufferCapacity(pixels);
    const bool validRotation = rotation == 0 || rotation == 90 || rotation == 180 || rotation == 270;
    if (!validRotation || width <= 0 || height <= 0 || width > kMaxSide || height > kMaxSide) return kFailed;
    if ((int64_t)width * height > kMaxPixels) return kFailed;
    const int64_t rowBytes = (int64_t)width * 4;
    if (strideBytes < rowBytes || capacity < (int64_t)(height - 1) * strideBytes + rowBytes) return kFailed;
    if (!engine->run(data, width, height, strideBytes, rotation)) return kFailed;
    return (jint)engine->lines().size();
}

const std::vector<ppocr::Line>& linesOf(jlong handle) {
    static const std::vector<ppocr::Line> none;
    const ppocr::Engine* engine = engines.find(handle);
    return engine == nullptr ? none : engine->lines();
}

jfloatArray geometry(JNIEnv* env, jlong handle) {
    std::vector<float> flat;
    for (const ppocr::Line& line : linesOf(handle)) {
        flat.push_back(line.confidence);
        flat.insert(flat.end(), line.quad, line.quad + 8);
        flat.push_back((float)line.words.size());
        for (const ppocr::Word& word : line.words) {
            flat.push_back(word.confidence);
            flat.insert(flat.end(), word.quad, word.quad + 8);
        }
    }
    jfloatArray result = env->NewFloatArray((jsize)flat.size());
    if (result != nullptr) env->SetFloatArrayRegion(result, 0, (jsize)flat.size(), flat.data());
    return result;
}

jobjectArray texts(JNIEnv* env, jlong handle) {
    std::vector<std::string> texts;
    for (const ppocr::Line& line : linesOf(handle)) {
        texts.push_back(line.text);
        for (const ppocr::Word& word : line.words) texts.push_back(word.text);
    }
    return toJStrings(env, texts);
}

jdoubleArray timings(JNIEnv* env, jlong handle) {
    const ppocr::Engine* engine = engines.find(handle);
    const ppocr::Timings t = engine == nullptr ? ppocr::Timings() : engine->timings();
    const double values[4] = {t.prepareMs, t.detectMs, t.postprocessMs, t.recogniseMs};
    jdoubleArray result = env->NewDoubleArray(4);
    if (result != nullptr) env->SetDoubleArrayRegion(result, 0, 4, values);
    return result;
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_com_oneloneraven_deaftly_ocr_paddle_NativePaddleOcr_create(
    JNIEnv* env, jobject, jobject assetManager, jstring modelDirectory, jint detSide, jint threads, jboolean fp16) {
    return guarded(env, jlong{0}, [&] { return create(env, assetManager, modelDirectory, detSide, threads, fp16); });
}

JNIEXPORT void JNICALL Java_com_oneloneraven_deaftly_ocr_paddle_NativePaddleOcr_release(JNIEnv*, jobject, jlong handle) {
    engines.remove(handle);
}

JNIEXPORT jint JNICALL Java_com_oneloneraven_deaftly_ocr_paddle_NativePaddleOcr_recognise(
    JNIEnv* env, jobject, jlong handle, jobject pixels, jintArray shape) {
    return guarded(env, kFailed, [&] { return recognise(env, handle, pixels, shape); });
}

JNIEXPORT jfloatArray JNICALL Java_com_oneloneraven_deaftly_ocr_paddle_NativePaddleOcr_geometry(JNIEnv* env, jobject, jlong handle) {
    return guarded(env, jfloatArray{}, [&] { return geometry(env, handle); });
}

JNIEXPORT jobjectArray JNICALL Java_com_oneloneraven_deaftly_ocr_paddle_NativePaddleOcr_texts(JNIEnv* env, jobject, jlong handle) {
    return guarded(env, jobjectArray{}, [&] { return texts(env, handle); });
}

JNIEXPORT jdoubleArray JNICALL Java_com_oneloneraven_deaftly_ocr_paddle_NativePaddleOcr_timings(JNIEnv* env, jobject, jlong handle) {
    return guarded(env, jdoubleArray{}, [&] { return timings(env, handle); });
}

}  // extern "C"
