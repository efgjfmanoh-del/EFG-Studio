#pragma once
#include <array>
#include <cstdint>
namespace efg {
// Causal monitor-only shifter. Fixed storage, no allocations in process().
class LiveShift {
public:
 static constexpr int delay=768;
 void reset() noexcept;
 void process(const float* input,float* output,int n,double hz,double semitones,double speedMs) noexcept;
private:
 static constexpr int size=4096;
 std::array<float,size> ring_{};
 uint64_t written_=0;
 double phase_=0,shift_=0,period_=240,blend_=0;
 double read(double delayFrames) const noexcept;
};
}
