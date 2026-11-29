#pragma once
namespace efg {
constexpr int formantSize=2048;
// PCM units (same scale as input). Returns windowed delta only; caller overlaps
// with Hann weights. On unsuitable frames returns false and zero delta.
bool formantDelta(const float* dry,const float* wet,float* delta) noexcept;
}
