#pragma once
#include <array>
namespace efg {
constexpr int pitchWindow=400;
constexpr int pitchRate=8000;
struct Pitch { double hz=0, confidence=0; };
Pitch estimatePitch(const float* input, int count) noexcept;
}
