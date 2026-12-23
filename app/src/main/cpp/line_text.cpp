#include "line_text.h"

#include <algorithm>
#include <cstddef>
#include <iterator>
#include <utility>

namespace ppocr {

namespace {

constexpr int kMinLeaderDots = 4;

struct Span {
    size_t from, to;
};

struct Reader {
    const std::vector<Token>& tokens;
    const std::vector<std::string>& dict;
    float step;

    std::string character(size_t i) const {
        const size_t index = (size_t)(tokens[i].id - 1);
        return index < dict.size() ? dict[index] : "";
    }

    float centre(size_t i) const { return (tokens[i].first + tokens[i].last + 1) * 0.5f * step; }

    int leaderDots(size_t i) const {
        const std::string c = character(i);
        if (c == "\u2026") return 3;
        return c == "." || c == "\u00b7" || c == "_" ? 1 : 0;
    }

    std::string text(const Span& span) const {
        std::string out;
        for (size_t i = span.from; i < span.to; i++) out += character(i);
        return out;
    }

    float confidence(const Span& span) const {
        float sum = 0;
        for (size_t i = span.from; i < span.to; i++) sum += tokens[i].prob;
        return sum / (span.to - span.from);
    }
};

Span withoutOuterSpaces(const Reader& reader) {
    Span span{0, reader.tokens.size()};
    while (span.from < span.to && reader.character(span.from) == " ") span.from++;
    while (span.to > span.from && reader.character(span.to - 1) == " ") span.to--;
    return span;
}

// Leaders set tight against a menu item become their own word; three dots or fewer is an ellipsis and stays.
std::vector<bool> leaders(const Reader& reader, const Span& line) {
    std::vector<bool> leader(reader.tokens.size(), false);
    for (size_t i = line.from; i < line.to;) {
        size_t j = i;
        int dots = 0;
        while (j < line.to && reader.leaderDots(j) > 0) dots += reader.leaderDots(j++);
        if (dots >= kMinLeaderDots) std::fill(leader.begin() + i, leader.begin() + j, true);
        i = std::max(j, i + 1);
    }
    return leader;
}

std::vector<Span> wordSpans(const Reader& reader, const Span& line) {
    const std::vector<bool> leader = leaders(reader, line);
    std::vector<Span> spans;
    size_t from = line.from;
    for (size_t i = line.from; i <= line.to; i++) {
        if (i == line.to || reader.character(i) == " ") {
            if (i > from) spans.push_back({from, i});
            from = i + 1;
        } else if (i > from && leader[i] != leader[i - 1]) {
            spans.push_back({from, i});
            from = i;
        }
    }
    return spans;
}

void placeWord(const float (&line)[8], float u0, float u1, Word& word) {
    const float us[4] = {u0, u1, u1, u0};
    for (int corner = 0; corner < 4; corner++) {
        const float v = corner < 2 ? 0.f : 1.f;
        for (int axis = 0; axis < 2; axis++) {
            const float tl = line[axis], tr = line[2 + axis], bl = line[6 + axis];
            word.quad[corner * 2 + axis] = tl + us[corner] * (tr - tl) + v * (bl - tl);
        }
    }
}

std::vector<Word> wordsIn(const Reader& reader, const Span& line, const float (&quad)[8], float cropWidth) {
    const std::vector<Span> spans = wordSpans(reader, line);
    const float reach = reader.centre(line.to - 1) - reader.centre(line.from);
    const float spacing = std::max(reader.step, reach / std::max<size_t>(1, line.to - line.from - 1));
    std::vector<Word> words;
    for (size_t s = 0; s < spans.size(); s++) {
        const float first = reader.centre(spans[s].from), last = reader.centre(spans[s].to - 1);
        float u0 = first - spacing / 2, u1 = last + spacing / 2;
        if (s > 0) u0 = std::max(u0, (reader.centre(spans[s - 1].to - 1) + first) / 2);
        if (s + 1 < spans.size()) u1 = std::min(u1, (last + reader.centre(spans[s + 1].from)) / 2);
        Word word;
        word.text = reader.text(spans[s]);
        word.confidence = reader.confidence(spans[s]);
        placeWord(quad, std::max(0.f, u0) / cropWidth, std::min(cropWidth, u1) / cropWidth, word);
        words.push_back(std::move(word));
    }
    return words;
}

}  // namespace

std::vector<Token> bestTokens(const float* scores, int steps, int classes) {
    std::vector<Token> tokens;
    int previous = 0;
    for (int t = 0; t < steps; t++) {
        const float* row = scores + (size_t)t * classes;
        const int best = (int)(std::max_element(row, row + classes) - row);
        if (best != 0 && best == previous) {
            tokens.back().last = t;
            tokens.back().prob = std::max(tokens.back().prob, row[best]);
        } else if (best != 0) {
            tokens.push_back({best, t, t, row[best]});
        }
        previous = best;
    }
    return tokens;
}

Line lineFrom(const std::vector<Token>& tokens, const std::vector<std::string>& dict, const float (&quad)[8], float cropWidth, int steps) {
    Line line;
    const Reader reader{tokens, dict, cropWidth / std::max(1, steps)};
    const Span span = withoutOuterSpaces(reader);
    if (span.from == span.to) return line;
    line.text = reader.text(span);
    line.confidence = reader.confidence(span);
    std::copy(std::begin(quad), std::end(quad), line.quad);
    line.words = wordsIn(reader, span, quad, cropWidth);
    return line;
}

}  // namespace ppocr
