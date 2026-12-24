#include "ppocr_engine.h"

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cmath>
#include <exception>
#include <thread>

namespace ppocr {

namespace {

constexpr int kDetStride = 32;
constexpr int kRecHeight = 48;
constexpr int kRecMinWidth = 16;
constexpr int kRecMaxWidth = 3200;

double nowMs() {
    return std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now().time_since_epoch()).count();
}

void sampleChannel(const uint8_t* rgb, int width, int height, float x, float y, int channel, float& out) {
    x = std::min(std::max(x, 0.f), width - 1.f);
    y = std::min(std::max(y, 0.f), height - 1.f);
    const int x0 = (int)x, y0 = (int)y;
    const int x1 = std::min(x0 + 1, width - 1), y1 = std::min(y0 + 1, height - 1);
    const float fx = x - x0, fy = y - y0;
    const float a = rgb[(y0 * width + x0) * 3 + channel], b = rgb[(y0 * width + x1) * 3 + channel];
    const float c = rgb[(y1 * width + x0) * 3 + channel], d = rgb[(y1 * width + x1) * 3 + channel];
    out = (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
}

ncnn::Mat straightened(const uint8_t* rgb, int width, int height, const TextBox& box) {
    const float* q = box.quad;
    const float leftX = q[0], topY = q[1], alongX = q[2] - q[0], alongY = q[3] - q[1], downX = q[6] - q[0], downY = q[7] - q[1];
    const float srcWidth = std::hypot(alongX, alongY);
    const float srcHeight = std::max(1.f, std::hypot(downX, downY));
    const int cropWidth = std::min(kRecMaxWidth, std::max(kRecMinWidth, (int)std::ceil(kRecHeight * srcWidth / srcHeight)));

    ncnn::Mat in(cropWidth, kRecHeight, 3);
    if (in.empty()) return in;
    for (int c = 0; c < 3; c++) {
        float* out = in.channel(2 - c);
        for (int j = 0; j < kRecHeight; j++) {
            const float v = (j + 0.5f) / kRecHeight;
            for (int i = 0; i < cropWidth; i++) {
                const float u = (i + 0.5f) / cropWidth;
                const float x = leftX + u * alongX + v * downX - 0.5f;
                const float y = topY + u * alongY + v * downY - 0.5f;
                float value;
                sampleChannel(rgb, width, height, x, y, c, value);
                out[j * cropWidth + i] = value / 127.5f - 1.f;
            }
        }
    }
    return in;
}

}  // namespace

bool Engine::load(AAssetManager* assets, const Config& config) {
    config_ = config;
    for (ncnn::Net* net : {&det_, &rec_}) {
        net->opt.use_fp16_packed = config.fp16;
        net->opt.use_fp16_storage = config.fp16;
        net->opt.use_fp16_arithmetic = config.fp16;
        net->opt.use_vulkan_compute = false;
    }
    det_.opt.num_threads = std::max(1, config.threads);
    rec_.opt.num_threads = 1;
    if (det_.load_param(assets, config.detParam.c_str()) != 0) return false;
    if (det_.load_model(assets, config.detBin.c_str()) != 0) return false;
    if (rec_.load_param(assets, config.recParam.c_str()) != 0) return false;
    if (rec_.load_model(assets, config.recBin.c_str()) != 0) return false;

    AAsset* asset = AAssetManager_open(assets, config.dictPath.c_str(), AASSET_MODE_BUFFER);
    if (!asset) return false;
    const char* data = static_cast<const char*>(AAsset_getBuffer(asset));
    const size_t size = data ? AAsset_getLength(asset) : 0;
    dict_.clear();
    size_t start = 0;
    for (size_t i = 0; i <= size; i++) {
        if (i == size || data[i] == '\n') {
            if (i > start || i < size) dict_.emplace_back(data + start, i - start);
            start = i + 1;
        }
    }
    while (!dict_.empty() && dict_.back().empty()) dict_.pop_back();
    AAsset_close(asset);
    return !dict_.empty();
}

bool Engine::run(const uint8_t* rgba, int width, int height, int strideBytes, int rotationDegrees) {
    const double t0 = nowMs();
    lines_.clear();
    const bool quarter = rotationDegrees == 90 || rotationDegrees == 270;
    const int uw = quarter ? height : width;
    const int uh = quarter ? width : height;
    std::vector<uint8_t> rgb((size_t)uw * uh * 3);
    for (int y = 0; y < uh; y++) {
        uint8_t* dst = &rgb[(size_t)y * uw * 3];
        for (int x = 0; x < uw; x++) {
            int sx, sy;
            switch (rotationDegrees) {
                case 90: sx = y; sy = height - 1 - x; break;
                case 180: sx = width - 1 - x; sy = height - 1 - y; break;
                case 270: sx = width - 1 - y; sy = x; break;
                default: sx = x; sy = y; break;
            }
            const uint8_t* src = rgba + (size_t)sy * strideBytes + (size_t)sx * 4;
            dst[0] = src[0];
            dst[1] = src[1];
            dst[2] = src[2];
            dst += 3;
        }
    }
    const double t1 = nowMs();
    timings_ = Timings();
    timings_.prepareMs = t1 - t0;

    std::optional<std::vector<TextBox>> detected = detect(rgb.data(), uw, uh);
    if (!detected) return false;
    std::vector<TextBox>& boxes = *detected;
    const double t2 = nowMs();

    std::sort(boxes.begin(), boxes.end(), [](const TextBox& a, const TextBox& b) {
        const float ay = (a.quad[1] + a.quad[7]) / 2, by = (b.quad[1] + b.quad[7]) / 2;
        return ay < by;
    });
    lines_.assign(boxes.size(), Line());
    std::vector<size_t> order(boxes.size());
    for (size_t i = 0; i < order.size(); i++) order[i] = i;
    std::vector<float> widths(boxes.size());
    for (size_t i = 0; i < boxes.size(); i++) {
        const float* q = boxes[i].quad;
        widths[i] = std::hypot(q[2] - q[0], q[3] - q[1]);
    }
    std::sort(order.begin(), order.end(), [&](size_t a, size_t b) { return widths[a] > widths[b]; });
    std::atomic<size_t> next{0};
    std::atomic<bool> failed{false};
    auto worker = [&]() {
        try {
            for (size_t i = next++; i < order.size() && !failed; i = next++) {
                std::optional<Line> line = recogniseLine(rgb.data(), uw, uh, boxes[order[i]]);
                if (line) {
                    lines_[order[i]] = std::move(*line);
                } else {
                    failed = true;
                }
            }
        } catch (...) {
            failed = true;
        }
    };
    const int workers = std::max(1, std::min<int>(config_.threads, (int)boxes.size()));
    std::vector<std::thread> pool;
    pool.reserve((size_t)workers);
    try {
        for (int i = 1; i < workers; i++) pool.emplace_back(worker);
    } catch (const std::exception&) {
        // The phone can't start another thread, so the ones already running do the work.
    }
    worker();
    for (auto& t : pool) t.join();
    if (failed) {
        lines_.clear();
        return false;
    }
    lines_.erase(std::remove_if(lines_.begin(), lines_.end(), [](const Line& l) { return l.text.empty(); }), lines_.end());
    const double t3 = nowMs();
    timings_.recogniseMs = t3 - t2;
    return true;
}

std::optional<std::vector<TextBox>> Engine::detect(const uint8_t* rgb, int width, int height) {
    const double t0 = nowMs();
    const float scale = std::min(1.f, (float)config_.detSide / (float)std::max(width, height));
    const int nw = std::max(kDetStride, (int)std::lround(width * scale / kDetStride) * kDetStride);
    const int nh = std::max(kDetStride, (int)std::lround(height * scale / kDetStride) * kDetStride);

    ncnn::Mat in = ncnn::Mat::from_pixels_resize(rgb, ncnn::Mat::PIXEL_RGB2BGR, width, height, nw, nh);
    if (in.empty()) return std::nullopt;
    const float mean[3] = {0.485f * 255.f, 0.456f * 255.f, 0.406f * 255.f};
    const float norm[3] = {1.f / 0.229f / 255.f, 1.f / 0.224f / 255.f, 1.f / 0.225f / 255.f};
    in.substract_mean_normalize(mean, norm);

    ncnn::Mat prob;
    {
        ncnn::Extractor ex = det_.create_extractor();
        if (ex.input("in0", in) != 0 || ex.extract("out0", prob) != 0 || prob.empty()) return std::nullopt;
    }
    const double t1 = nowMs();
    timings_.detectMs = t1 - t0;

    const float* map = prob.channel(0);
    std::vector<TextBox> boxes = findTextBoxes(std::vector<float>(map, map + (size_t)prob.w * prob.h), prob.w, width, height);
    timings_.postprocessMs = nowMs() - t1;
    return boxes;
}

std::optional<Line> Engine::recogniseLine(const uint8_t* rgb, int width, int height, const TextBox& box) const {
    const ncnn::Mat in = straightened(rgb, width, height, box);
    if (in.empty()) return std::nullopt;
    ncnn::Mat out;
    {
        ncnn::Extractor ex = rec_.create_extractor();
        if (ex.input("in0", in) != 0 || ex.extract("out0", out) != 0 || out.empty()) return std::nullopt;
    }
    return lineFrom(bestTokens(out, out.h, out.w), dict_, box.quad, (float)in.w, out.h);
}

}  // namespace ppocr
