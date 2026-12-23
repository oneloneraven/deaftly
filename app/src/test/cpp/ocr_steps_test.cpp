#include <cmath>
#include <cstdio>
#include <string>
#include <vector>

#include "line_text.h"
#include "text_boxes.h"

namespace {

int failures = 0;

void check(bool passed, const char* what) {
    if (passed) return;
    failures++;
    std::printf("FAILED: %s\n", what);
}

bool near(float a, float b) { return std::fabs(a - b) < 0.01f; }

constexpr int kMapWidth = 64;
constexpr int kMapHeight = 32;

struct TextMap {
    std::vector<float> values = std::vector<float>(kMapWidth * kMapHeight, 0.f);

    TextMap& fill(int x, int y, int width, int height, float value) {
        for (int j = y; j < y + height; j++) {
            for (int i = x; i < x + width; i++) values[j * kMapWidth + i] = value;
        }
        return *this;
    }

    std::vector<ppocr::TextBox> boxes(int scale = 1) const {
        return ppocr::findTextBoxes(values, kMapWidth, kMapWidth * scale, kMapHeight * scale);
    }
};

void textBoxes() {
    check(TextMap().boxes().empty(), "an empty map has no boxes");
    check(ppocr::findTextBoxes({}, 0, 10, 10).empty(), "a missing map has no boxes");
    check(TextMap().fill(10, 10, 20, 6, 0.5f).boxes().empty(), "a faint region is ignored");
    check(TextMap().fill(10, 10, 20, 2, 0.9f).boxes().empty(), "a region too thin to read is ignored");
    check(TextMap().fill(0, 0, 20, 6, 0.9f).fill(40, 20, 20, 6, 0.9f).boxes().size() == 2, "separate regions are separate boxes");
    check(TextMap().fill(0, 0, 10, 6, 0.9f).fill(10, 6, 10, 6, 0.9f).boxes().size() == 1, "regions touching at a corner are one box");

    const auto wide = TextMap().fill(20, 10, 20, 6, 0.9f).boxes(2);
    check(wide.size() == 1 && near(wide[0].score, 0.9f), "a box keeps its score");
    const float reach = 20 * 6 * 1.5f / (2 * (20 + 6));
    check(near(wide[0].quad[0], (20 - reach) * 2) && near(wide[0].quad[1], (10 - reach) * 2), "a box is widened and scaled at its top left");
    check(near(wide[0].quad[4], (40 + reach) * 2) && near(wide[0].quad[5], (16 + reach) * 2), "a box is widened and scaled at its bottom right");

    const auto whole = TextMap().fill(0, 0, kMapWidth, kMapHeight, 0.9f).boxes();
    check(whole.size() == 1 && whole[0].quad[0] == 0 && whole[0].quad[4] == kMapWidth && whole[0].quad[5] == kMapHeight, "a box stays inside the picture");

    TextMap slanted;
    for (int i = 0; i < 24; i++) slanted.fill(10 + i, 4 + i / 2, 1, 6, 0.9f);
    const auto slant = slanted.boxes();
    check(slant.size() == 1 && slant[0].quad[3] > slant[0].quad[1] + 5, "a slanted line gives a slanted box");
}

const std::vector<std::string> kDictionary = {"a", "b", ".", "\u2026", " "};
constexpr int kA = 1, kB = 2, kDot = 3, kEllipsis = 4, kSpace = 5, kUnknown = 9;
constexpr float kQuad[8] = {0, 0, 100, 0, 100, 10, 0, 10};

ppocr::Line read(const std::vector<int>& ids) {
    std::vector<ppocr::Token> tokens;
    for (int i = 0; i < (int)ids.size(); i++) tokens.push_back({ids[i], i, i, 0.5f});
    return ppocr::lineFrom(tokens, kDictionary, kQuad, 100, (int)ids.size());
}

std::string words(const ppocr::Line& line) {
    std::string out;
    for (const auto& word : line.words) out += "[" + word.text + "]";
    return out;
}

void bestTokens() {
    const float scores[] = {
        0.1f, 0.8f, 0.1f,
        0.1f, 0.9f, 0.0f,
        0.9f, 0.1f, 0.0f,
        0.1f, 0.7f, 0.2f,
        0.1f, 0.2f, 0.7f,
    };
    const auto tokens = ppocr::bestTokens(scores, 5, 3);
    check(tokens.size() == 3, "repeats merge unless a blank separates them");
    check(tokens[0].id == 1 && tokens[0].first == 0 && tokens[0].last == 1 && near(tokens[0].prob, 0.9f), "a repeated character keeps its best score");
    check(tokens[1].id == 1 && tokens[2].id == 2, "characters stay in order");
    check(ppocr::bestTokens(scores, 0, 3).empty(), "no steps give no characters");
}

void lineText() {
    check(read({}).text.empty(), "nothing read gives an empty line");
    check(read({kSpace, kSpace}).text.empty(), "only spaces give an empty line");
    check(read({kSpace, kA, kSpace, kB, kSpace}).text == "a b", "outer spaces are dropped");
    check(words(read({kA, kB, kSpace, kA})) == "[ab][a]", "a space separates words");
    check(words(read({kA, kSpace, kSpace, kB})) == "[a][b]", "two spaces make no empty word");
    check(words(read({kA, kDot, kDot, kDot})) == "[a...]", "three dots stay with their word");
    check(words(read({kA, kDot, kDot, kDot, kDot, kB})) == "[a][....][b]", "a run of dots is a word of its own");
    check(words(read({kA, kEllipsis, kDot, kB})) == "[a][\u2026.][b]", "an ellipsis counts as three dots");
    check(read({kA, kUnknown, kB}).text == "ab", "a character missing from the dictionary is skipped");
    check(near(read({kA, kB}).confidence, 0.5f), "confidence is the average");

    const auto line = read({kA, kSpace, kB, kB});
    check(line.words[0].quad[0] == 0 && near(line.words[1].quad[2], 100), "words reach the ends of the line");
    check(line.words[0].quad[2] <= line.words[1].quad[0], "words don't overlap");
    check(line.words[1].quad[5] == 10, "words are as tall as the line");
}

}  // namespace

int main() {
    textBoxes();
    bestTokens();
    lineText();
    if (failures == 0) std::printf("All passed\n");
    return failures == 0 ? 0 : 1;
}
