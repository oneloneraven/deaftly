#pragma once

#include <vector>

namespace ppocr {

struct TextBox {
    float quad[8];
    float score;
};

std::vector<TextBox> findTextBoxes(const std::vector<float>& textMap, int mapWidth, int width, int height);

}  // namespace ppocr
