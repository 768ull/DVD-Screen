#pragma once
#include <cmath>

namespace dvd {

static const int COLOR_COUNT = 7;
static const float CLASSIC_SPEED = 125.0f;

struct Motion {
    float x;
    float y;
    float vx;
    float vy;
    int color;
};

inline bool advance(Motion& motion, float seconds, float maxX, float maxY) {
    motion.x += motion.vx * seconds;
    motion.y += motion.vy * seconds;

    bool bounced = false;
    if (motion.x < 0.0f) {
        motion.x = 0.0f;
        motion.vx = std::fabs(motion.vx);
        bounced = true;
    } else if (motion.x > maxX) {
        motion.x = maxX;
        motion.vx = -std::fabs(motion.vx);
        bounced = true;
    }

    if (motion.y < 0.0f) {
        motion.y = 0.0f;
        motion.vy = std::fabs(motion.vy);
        bounced = true;
    } else if (motion.y > maxY) {
        motion.y = maxY;
        motion.vy = -std::fabs(motion.vy);
        bounced = true;
    }

    if (bounced) {
        motion.color = (motion.color + 1) % COLOR_COUNT;
    }
    return bounced;
}

} // namespace dvd
