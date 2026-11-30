#include "motion.hpp"
#include <cassert>
#include <cmath>
#include <iostream>

int main() {
    dvd::Motion right = { 9.0f, 4.0f, 125.0f, 0.0f, 0 };
    assert(dvd::advance(right, 0.02f, 10.0f, 10.0f));
    assert(std::fabs(right.x - 10.0f) < 0.0001f);
    assert(right.vx < 0.0f);
    assert(right.color == 1);

    dvd::Motion left = { 1.0f, 4.0f, -125.0f, 0.0f, 6 };
    assert(dvd::advance(left, 0.02f, 10.0f, 10.0f));
    assert(left.x == 0.0f);
    assert(left.vx > 0.0f);
    assert(left.color == 0);

    dvd::Motion corner = { 1.0f, 1.0f, -125.0f, -125.0f, 2 };
    assert(dvd::advance(corner, 0.02f, 10.0f, 10.0f));
    assert(corner.color == 3);

    dvd::Motion freeMove = { 3.0f, 3.0f, 50.0f, 25.0f, 4 };
    assert(!dvd::advance(freeMove, 0.01f, 10.0f, 10.0f));
    assert(std::fabs(freeMove.x - 3.5f) < 0.0001f);
    assert(std::fabs(freeMove.y - 3.25f) < 0.0001f);
    assert(freeMove.color == 4);

    std::cout << "DVD Screen motion tests passed\n";
    return 0;
}
