#pragma once

#include <string>
#include <vector>

namespace ppocr {

struct Word {
    std::string text;
    float quad[8] = {};
    float confidence = 0;
};

struct Line {
    std::string text;
    float quad[8] = {};
    float confidence = 0;
    std::vector<Word> words;
};

struct Token {
    int id, first, last;
    float prob;
};

std::vector<Token> bestTokens(const float* scores, int steps, int classes);

Line lineFrom(const std::vector<Token>& tokens, const std::vector<std::string>& dict, const float (&quad)[8], float cropWidth, int steps);

}  // namespace ppocr
