#pragma once

#include <android/asset_manager.h>

#include <cstdint>
#include <optional>
#include <string>
#include <vector>

#include "line_text.h"
#include "net.h"
#include "text_boxes.h"

namespace ppocr {

struct Timings {
    double prepareMs = 0;
    double detectMs = 0;
    double postprocessMs = 0;
    double recogniseMs = 0;
};

struct Config {
    std::string detParam, detBin, recParam, recBin, dictPath;
    int detSide = 960;
    int threads = 4;
    bool fp16 = true;
};

class Engine {
public:
    bool load(AAssetManager* assets, const Config& config);

    // False when recognition failed, which leaves no lines.
    bool run(const uint8_t* rgba, int width, int height, int strideBytes, int rotationDegrees);

    const std::vector<Line>& lines() const { return lines_; }
    const Timings& timings() const { return timings_; }

private:
    std::optional<std::vector<TextBox>> detect(const uint8_t* rgb, int width, int height);
    std::optional<Line> recogniseLine(const uint8_t* rgb, int width, int height, const TextBox& box) const;

    ncnn::Net det_;
    ncnn::Net rec_;
    std::vector<std::string> dict_;
    Config config_;
    std::vector<Line> lines_;
    Timings timings_;
};

}  // namespace ppocr
