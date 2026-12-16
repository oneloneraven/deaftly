#include <android/asset_manager_jni.h>
#include <jni.h>

#include <algorithm>
#include <cmath>
#include <cstdlib>
#include <limits>
#include <memory>
#include <mutex>
#include <set>
#include <string>
#include <vector>

#include "jni_strings.h"
#include "sherpa-ncnn/csrc/endpoint.h"
#include "sherpa-ncnn/csrc/features.h"
#include "sherpa-ncnn/csrc/greedy-search-decoder.h"
#include "sherpa-ncnn/csrc/model.h"
#include "sherpa-ncnn/csrc/modified-beam-search-decoder.h"
#include "sherpa-ncnn/csrc/stream.h"
#include "sherpa-ncnn/csrc/symbol-table.h"

namespace {

constexpr jint kSampleRate = 16000;
constexpr jint kMaxSamples = 10 * kSampleRate;
constexpr jint kNoChange = 0;
constexpr jint kPartial = 1;
constexpr jint kEndpoint = 2;
constexpr jint kSplit = 3;
constexpr jint kMaxPaths = 8;
constexpr int32_t kSubsampling = 4;
constexpr float kFrameShiftSeconds = 0.01f;
constexpr float kNever = std::numeric_limits<float>::infinity();

// Beam search misbehaves in silence, so greedy search gives the text and endpoint and beam search only adds hypotheses.
struct Engine {
    std::unique_ptr<sherpa_ncnn::Model> model;
    std::unique_ptr<sherpa_ncnn::GreedySearchDecoder> greedy;
    std::unique_ptr<sherpa_ncnn::ModifiedBeamSearchDecoder> beam;
    std::unique_ptr<sherpa_ncnn::Endpoint> endpoint;
    std::unique_ptr<sherpa_ncnn::Stream> stream;
    sherpa_ncnn::DecoderResult beamResult;
    sherpa_ncnn::SymbolTable symbols;
    int32_t paths = 1;
    float longMessageSeconds = kNever;
    std::string last;
    std::string current;
    std::vector<std::string> hypothesisTexts;
    std::vector<float> hypothesisScores;
};

std::mutex registryLock;
std::set<Engine*> registry;

Engine* lookup(jlong handle) {
    auto* engine = reinterpret_cast<Engine*>(handle);
    std::lock_guard<std::mutex> guard(registryLock);
    return registry.count(engine) ? engine : nullptr;
}

std::string textOf(const Engine* engine, const std::vector<int32_t>& tokens, size_t from, size_t to) {
    std::string text;
    for (size_t i = from; i < to; ++i) text += engine->symbols[tokens[i]];
    return text;
}

std::string textOf(const Engine* engine, const std::vector<int32_t>& tokens, size_t from) {
    return textOf(engine, tokens, from, tokens.size());
}

bool startsWord(const Engine* engine, int32_t token) {
    const std::string& piece = engine->symbols[token];
    return !piece.empty() && piece[0] == ' ';
}

bool isFinite(const ncnn::Mat& mat) {
    if (mat.elemsize != sizeof(float)) return true;
    const float* values = mat;
    return std::all_of(values, values + mat.total(), [](float v) { return std::isfinite(v); });
}

void restart(Engine* engine) {
    sherpa_ncnn::Stream* stream = engine->stream.get();
    stream->SetResult(engine->greedy->GetEmptyResult());
    stream->Reset();
    stream->SetStates(engine->model->GetEncoderInitStates());
    if (engine->beam) engine->beamResult = engine->beam->GetEmptyResult();
}

void decode(Engine* engine) {
    sherpa_ncnn::Stream* stream = engine->stream.get();
    const int32_t segment = engine->model->Segment();
    while (stream->GetNumProcessedFrames() + segment < stream->NumFramesReady()) {
        ncnn::Mat features = stream->GetFrames(stream->GetNumProcessedFrames(), segment);
        stream->GetNumProcessedFrames() += engine->model->Offset();
        auto [encoderOut, states] = engine->model->RunEncoder(features, stream->GetStates());
        // The encoder carries its state forward forever, so one non-finite value would garble everything after it.
        if (!isFinite(encoderOut) || !std::all_of(states.begin(), states.end(), isFinite)) {
            restart(engine);
            return;
        }
        engine->greedy->Decode(encoderOut, &stream->GetResult());
        if (engine->beam) engine->beam->Decode(encoderOut, &engine->beamResult);
        stream->SetStates(states);
    }
}

std::string greedyText(const Engine* engine) {
    sherpa_ncnn::DecoderResult result = engine->stream->GetResult();
    engine->greedy->StripLeadingBlanks(&result);
    return textOf(engine, result.tokens, 0);
}

bool isEndpoint(const Engine* engine) {
    const int32_t trailing = engine->stream->GetResult().num_trailing_blanks * kSubsampling;
    return engine->endpoint->IsEndpoint(engine->stream->GetNumProcessedFrames(), trailing, kFrameShiftSeconds);
}

void keepHypotheses(Engine* engine) {
    engine->hypothesisTexts.clear();
    engine->hypothesisScores.clear();
    if (!engine->beam) return;
    const size_t contextSize = (size_t)engine->model->ContextSize();
    for (const auto& hyp : engine->beamResult.hyps.GetTopK(engine->paths, true)) {
        engine->hypothesisTexts.push_back(textOf(engine, hyp.ys, contextSize));
        engine->hypothesisScores.push_back((float)hyp.log_prob);
    }
}

sherpa_ncnn::DecoderResult restarted(const sherpa_ncnn::Decoder& decoder, const sherpa_ncnn::DecoderResult& previous) {
    sherpa_ncnn::DecoderResult next = decoder.GetEmptyResult();
    next.frame_offset = previous.frame_offset;
    next.decoder_out = previous.decoder_out;
    return next;
}

bool isLong(Engine* engine) {
    return (float)engine->stream->GetNumProcessedFrames() * kFrameShiftSeconds >= engine->longMessageSeconds;
}

size_t lastWordStart(const Engine* engine, const std::vector<int32_t>& tokens, size_t context) {
    for (size_t i = tokens.size(); i > context + 1; --i) {
        if (startsWord(engine, tokens[i - 1])) return i - 1;
    }
    return context;
}

// Each path may place the word a frame or two apart, so it splits at its own word start nearest the greedy one.
size_t nearestWordStart(const Engine* engine, const sherpa_ncnn::Hypothesis& hyp, int32_t frame, size_t context) {
    size_t best = hyp.ys.size();
    int32_t bestDistance = std::numeric_limits<int32_t>::max();
    for (size_t i = context + 1; i < hyp.ys.size(); ++i) {
        const int32_t distance = std::abs(hyp.timestamps[i - context] - frame);
        if (startsWord(engine, hyp.ys[i]) && distance < bestDistance) {
            best = i;
            bestDistance = distance;
        }
    }
    return best;
}

template <typename T>
void dropFront(std::vector<T>& values, size_t count) {
    values.erase(values.begin(), values.begin() + (std::ptrdiff_t)count);
}

void splitHypotheses(Engine* engine, int32_t frame) {
    const size_t context = (size_t)engine->model->ContextSize();
    std::vector<sherpa_ncnn::Hypothesis> hyps = engine->beamResult.hyps.GetTopK(engine->paths, true);
    engine->hypothesisTexts.clear();
    engine->hypothesisScores.clear();
    double best = -std::numeric_limits<double>::infinity();
    for (const auto& hyp : hyps) best = std::max(best, hyp.log_prob);
    sherpa_ncnn::Hypotheses carried;
    for (auto& hyp : hyps) {
        const size_t word = nearestWordStart(engine, hyp, frame, context);
        engine->hypothesisTexts.push_back(textOf(engine, hyp.ys, context, word));
        engine->hypothesisScores.push_back((float)hyp.log_prob);
        dropFront(hyp.ys, word - context);
        dropFront(hyp.timestamps, word - context);
        // Shifting every path by the same amount keeps their order while the next message's scores start near zero.
        hyp.log_prob -= best;
        carried.Add(std::move(hyp));
    }
    engine->beamResult.hyps = std::move(carried);
    engine->beamResult.decoder_out = ncnn::Mat();
}

// Carrying the last word into the next message keeps the cut between words and the decoding unbroken.
bool splitBeforeLastWord(Engine* engine) {
    sherpa_ncnn::Stream* stream = engine->stream.get();
    sherpa_ncnn::DecoderResult& result = stream->GetResult();
    const size_t context = (size_t)engine->model->ContextSize();
    const size_t word = lastWordStart(engine, result.tokens, context);
    if (word == context) return false;
    engine->current = textOf(engine, result.tokens, context, word);
    if (engine->beam) splitHypotheses(engine, result.timestamps[word - context]);
    dropFront(result.tokens, word - context);
    dropFront(result.timestamps, word - context);
    stream->Reset();
    return true;
}

void reset(Engine* engine) {
    sherpa_ncnn::Stream* stream = engine->stream.get();
    stream->SetResult(restarted(*engine->greedy, stream->GetResult()));
    stream->Reset();
    if (engine->beam) engine->beamResult = restarted(*engine->beam, engine->beamResult);
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_create(
    JNIEnv* env, jobject, jobject assetManager, jstring dir, jint threads, jfloat trailingSilence, jint paths) {
    if (assetManager == nullptr || dir == nullptr || threads < 1 || threads > 8 || !(trailingSilence > 0.0f)) return 0;
    if (paths < 1 || paths > kMaxPaths) return 0;
    AAssetManager* assets = AAssetManager_fromJava(env, assetManager);
    if (assets == nullptr) return 0;
    const std::string root = toUtf8(env, dir) + "/";

    sherpa_ncnn::FeatureExtractorConfig features;
    features.sampling_rate = kSampleRate;
    features.feature_dim = 80;
    sherpa_ncnn::ModelConfig model;
    model.encoder_param = root + "encoder.ncnn.param";
    model.encoder_bin = root + "encoder.ncnn.bin";
    model.decoder_param = root + "decoder.ncnn.param";
    model.decoder_bin = root + "decoder.ncnn.bin";
    model.joiner_param = root + "joiner.ncnn.param";
    model.joiner_bin = root + "joiner.ncnn.bin";
    model.tokens = root + "tokens.txt";
    model.use_vulkan_compute = false;
    model.encoder_opt.num_threads = threads;
    model.decoder_opt.num_threads = threads;
    model.joiner_opt.num_threads = threads;
    // fp16 storage, ncnn's default on ARM, can overflow the encoder state on a long stream; bf16 keeps fp32's range.
    for (ncnn::Option* opt : {&model.encoder_opt, &model.decoder_opt, &model.joiner_opt}) {
        opt->use_fp16_packed = false;
        opt->use_fp16_storage = false;
        opt->use_fp16_arithmetic = false;
        opt->use_bf16_storage = true;
    }
    const sherpa_ncnn::EndpointConfig endpoint(sherpa_ncnn::EndpointRule(false, 2.4f, 0.0f),
                                               sherpa_ncnn::EndpointRule(true, trailingSilence, 0.0f),
                                               // Long messages are split between words in accept instead.
                                               sherpa_ncnn::EndpointRule(false, 0.0f, kNever));

    auto engine = std::make_unique<Engine>();
    engine->model = sherpa_ncnn::Model::Create(assets, model);
    if (!engine->model) return 0;
    engine->greedy = std::make_unique<sherpa_ncnn::GreedySearchDecoder>(engine->model.get());
    if (paths > 1) {
        engine->beam = std::make_unique<sherpa_ncnn::ModifiedBeamSearchDecoder>(engine->model.get(), paths);
        engine->beamResult = engine->beam->GetEmptyResult();
    }
    engine->endpoint = std::make_unique<sherpa_ncnn::Endpoint>(endpoint);
    engine->stream = std::make_unique<sherpa_ncnn::Stream>(features);
    engine->stream->SetResult(engine->greedy->GetEmptyResult());
    engine->stream->SetStates(engine->model->GetEncoderInitStates());
    engine->symbols = sherpa_ncnn::SymbolTable(assets, model.tokens);
    engine->paths = paths;
    Engine* raw = engine.release();
    std::lock_guard<std::mutex> guard(registryLock);
    registry.insert(raw);
    return reinterpret_cast<jlong>(raw);
}

JNIEXPORT jint JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_accept(
    JNIEnv* env, jobject, jlong handle, jfloatArray samples) {
    Engine* engine = lookup(handle);
    if (engine == nullptr || samples == nullptr) return kNoChange;
    const jsize count = env->GetArrayLength(samples);
    if (count <= 0 || count > kMaxSamples) return kNoChange;
    std::vector<float> buffer((size_t)count);
    env->GetFloatArrayRegion(samples, 0, count, buffer.data());
    if (env->ExceptionCheck()) return kNoChange;

    engine->stream->AcceptWaveform(kSampleRate, buffer.data(), (int32_t)count);
    decode(engine);
    const bool endpoint = isEndpoint(engine);
    engine->current = greedyText(engine);
    if (endpoint) {
        keepHypotheses(engine);
        reset(engine);
        engine->last.clear();
        return kEndpoint;
    }
    if (isLong(engine) && splitBeforeLastWord(engine)) {
        engine->last.clear();
        return kSplit;
    }
    if (engine->current == engine->last) return kNoChange;
    engine->last = engine->current;
    return kPartial;
}

JNIEXPORT jboolean JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_splitAfter(
    JNIEnv*, jobject, jlong handle, jfloat seconds) {
    Engine* engine = lookup(handle);
    if (engine == nullptr || !(seconds > 0.0f)) return JNI_FALSE;
    engine->longMessageSeconds = seconds;
    return JNI_TRUE;
}

JNIEXPORT jstring JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_text(JNIEnv* env, jobject, jlong handle) {
    Engine* engine = lookup(handle);
    return toJString(env, engine == nullptr ? std::string() : engine->current);
}

JNIEXPORT jobjectArray JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_hypothesisTexts(
    JNIEnv* env, jobject, jlong handle) {
    Engine* engine = lookup(handle);
    const std::vector<std::string> empty;
    const auto& texts = engine == nullptr ? empty : engine->hypothesisTexts;
    jobjectArray out = env->NewObjectArray((jsize)texts.size(), env->FindClass("java/lang/String"), nullptr);
    if (out == nullptr) return nullptr;
    for (size_t i = 0; i < texts.size(); ++i) {
        jstring text = toJString(env, texts[i]);
        env->SetObjectArrayElement(out, (jsize)i, text);
        env->DeleteLocalRef(text);
    }
    return out;
}

JNIEXPORT jfloatArray JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_hypothesisScores(
    JNIEnv* env, jobject, jlong handle) {
    Engine* engine = lookup(handle);
    const std::vector<float> empty;
    const auto& scores = engine == nullptr ? empty : engine->hypothesisScores;
    jfloatArray out = env->NewFloatArray((jsize)scores.size());
    if (out != nullptr) env->SetFloatArrayRegion(out, 0, (jsize)scores.size(), scores.data());
    return out;
}

JNIEXPORT void JNICALL Java_com_oneloneraven_deaftly_speech_NativeSherpa_release(JNIEnv*, jobject, jlong handle) {
    Engine* engine;
    {
        std::lock_guard<std::mutex> guard(registryLock);
        auto found = registry.find(reinterpret_cast<Engine*>(handle));
        if (found == registry.end()) return;
        engine = *found;
        registry.erase(found);
    }
    delete engine;
}

}  // extern "C"
