#include "text_boxes.h"

#include <algorithm>
#include <cmath>
#include <cstddef>
#include <cstdint>

namespace ppocr {

namespace {

constexpr float kBinaryThreshold = 0.3f;
constexpr float kBoxThreshold = 0.6f;
constexpr float kUnclipRatio = 1.5f;
constexpr float kMinSide = 3.f;
constexpr size_t kMinPixels = 4;
constexpr size_t kMaxBoxes = 1000;

struct P {
    float x, y;
};

float cross(const P& o, const P& a, const P& b) {
    return (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x);
}

std::vector<P> convexHull(std::vector<P> pts) {
    std::sort(pts.begin(), pts.end(), [](const P& a, const P& b) { return a.x < b.x || (a.x == b.x && a.y < b.y); });
    pts.erase(std::unique(pts.begin(), pts.end(), [](const P& a, const P& b) { return a.x == b.x && a.y == b.y; }), pts.end());
    const size_t n = pts.size();
    if (n < 3) return pts;
    std::vector<P> hull(2 * n);
    size_t k = 0;
    for (size_t i = 0; i < n; i++) {
        while (k >= 2 && cross(hull[k - 2], hull[k - 1], pts[i]) <= 0) k--;
        hull[k++] = pts[i];
    }
    for (size_t i = n - 1, t = k + 1; i > 0; i--) {
        while (k >= t && cross(hull[k - 2], hull[k - 1], pts[i - 1]) <= 0) k--;
        hull[k++] = pts[i - 1];
    }
    hull.resize(k - 1);
    return hull;
}

struct Rect {
    P centre;
    P dir;
    float width;
    float height;
};

bool minAreaRect(const std::vector<P>& hull, Rect& out) {
    if (hull.size() < 3) return false;
    float bestArea = INFINITY;
    for (size_t i = 0; i < hull.size(); i++) {
        const P& a = hull[i];
        const P& b = hull[(i + 1) % hull.size()];
        float ex = b.x - a.x, ey = b.y - a.y;
        const float len = std::sqrt(ex * ex + ey * ey);
        if (len < 1e-6f) continue;
        const float ux = ex / len, uy = ey / len, vx = -uy, vy = ux;
        float minU = INFINITY, maxU = -INFINITY, minV = INFINITY, maxV = -INFINITY;
        for (const P& p : hull) {
            const float u = p.x * ux + p.y * uy;
            const float v = p.x * vx + p.y * vy;
            minU = std::min(minU, u);
            maxU = std::max(maxU, u);
            minV = std::min(minV, v);
            maxV = std::max(maxV, v);
        }
        const float area = (maxU - minU) * (maxV - minV);
        if (area < bestArea) {
            bestArea = area;
            const float cu = (minU + maxU) / 2, cv = (minV + maxV) / 2;
            out.centre = {cu * ux + cv * vx, cu * uy + cv * vy};
            out.dir = {ux, uy};
            out.width = maxU - minU;
            out.height = maxV - minV;
        }
    }
    return bestArea < INFINITY;
}

void makeTextRect(Rect& r) {
    if (r.height > r.width) {
        std::swap(r.width, r.height);
        r.dir = {-r.dir.y, r.dir.x};
    }
    if (r.dir.x < 0 || (r.dir.x == 0 && r.dir.y < 0)) r.dir = {-r.dir.x, -r.dir.y};
}

struct Region {
    std::vector<int> pixels;
    int minY, maxY;
    float score;
};

Region growRegion(const std::vector<float>& map, int mw, int start, std::vector<uint8_t>& visited) {
    const int mh = (int)(map.size() / mw);
    Region region{{}, start / mw, start / mw, 0.f};
    std::vector<int> stack{start};
    visited[start] = 1;
    double sum = 0;
    while (!stack.empty()) {
        const int cur = stack.back();
        stack.pop_back();
        region.pixels.push_back(cur);
        sum += map[cur];
        const int cy = cur / mw, cx = cur % mw;
        region.minY = std::min(region.minY, cy);
        region.maxY = std::max(region.maxY, cy);
        for (int ny = std::max(0, cy - 1); ny <= std::min(mh - 1, cy + 1); ny++) {
            for (int nx = std::max(0, cx - 1); nx <= std::min(mw - 1, cx + 1); nx++) {
                const int ni = ny * mw + nx;
                if (visited[ni] || map[ni] <= kBinaryThreshold) continue;
                visited[ni] = 1;
                stack.push_back(ni);
            }
        }
    }
    region.score = (float)(sum / region.pixels.size());
    return region;
}

std::vector<P> outline(const Region& region, int mw) {
    const int rows = region.maxY - region.minY + 1;
    std::vector<int> rowMin(rows, INT32_MAX), rowMax(rows, -1);
    for (int idx : region.pixels) {
        const int row = idx / mw - region.minY, x = idx % mw;
        rowMin[row] = std::min(rowMin[row], x);
        rowMax[row] = std::max(rowMax[row], x);
    }
    std::vector<P> pts;
    for (int row = 0; row < rows; row++) {
        const float y = (float)(row + region.minY);
        pts.push_back({(float)rowMin[row], y});
        pts.push_back({(float)rowMin[row], y + 1});
        pts.push_back({(float)rowMax[row] + 1, y});
        pts.push_back({(float)rowMax[row] + 1, y + 1});
    }
    return pts;
}

TextBox widened(const Rect& rect, float score, float sx, float sy, int width, int height) {
    const float distance = rect.width * rect.height * kUnclipRatio / (2.f * (rect.width + rect.height));
    const float hw = rect.width / 2 + distance, hh = rect.height / 2 + distance;
    const P d = rect.dir, n = {-rect.dir.y, rect.dir.x};
    const P corners[4] = {
        {rect.centre.x - d.x * hw - n.x * hh, rect.centre.y - d.y * hw - n.y * hh},
        {rect.centre.x + d.x * hw - n.x * hh, rect.centre.y + d.y * hw - n.y * hh},
        {rect.centre.x + d.x * hw + n.x * hh, rect.centre.y + d.y * hw + n.y * hh},
        {rect.centre.x - d.x * hw + n.x * hh, rect.centre.y - d.y * hw + n.y * hh},
    };
    TextBox box;
    box.score = score;
    for (int i = 0; i < 4; i++) {
        box.quad[i * 2] = std::min(std::max(corners[i].x * sx, 0.f), (float)width);
        box.quad[i * 2 + 1] = std::min(std::max(corners[i].y * sy, 0.f), (float)height);
    }
    return box;
}

}  // namespace

std::vector<TextBox> findTextBoxes(const std::vector<float>& textMap, int mapWidth, int width, int height) {
    std::vector<TextBox> boxes;
    if (mapWidth <= 0 || textMap.empty()) return boxes;
    const float sx = (float)width / mapWidth, sy = (float)height / (textMap.size() / mapWidth);
    std::vector<uint8_t> visited(textMap.size(), 0);
    for (int start = 0; start < (int)textMap.size() && boxes.size() < kMaxBoxes; start++) {
        if (visited[start] || textMap[start] <= kBinaryThreshold) continue;
        const Region region = growRegion(textMap, mapWidth, start, visited);
        if (region.pixels.size() < kMinPixels || region.score < kBoxThreshold) continue;
        Rect rect;
        if (!minAreaRect(convexHull(outline(region, mapWidth)), rect)) continue;
        makeTextRect(rect);
        if (std::min(rect.width, rect.height) < kMinSide) continue;
        boxes.push_back(widened(rect, region.score, sx, sy, width, height));
    }
    return boxes;
}

}  // namespace ppocr
