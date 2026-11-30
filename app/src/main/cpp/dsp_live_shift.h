#pragma once
#include <array>
#include <cstdint>
namespace efg {
// Causal broad-band envelope matching, not a full LPC formant model.
class LiveEnvelope {
public:
 void reset() noexcept;
 double process(double dry,double wet,double strength) noexcept;
private:
 std::array<double,5> dryLow_{},wetLow_{};
 std::array<double,6> dryEnergy_{},wetEnergy_{},gain_{1,1,1,1,1,1},goal_{1,1,1,1,1,1};
 unsigned count_=0;
};
// Causal monitor-only shifter. Fixed storage, no allocations in process().
class LiveShift {
public:
 static constexpr int delay=768;
 void reset() noexcept;
 void process(const float* input,float* output,int n,double hz,double semitones,double speedMs,bool preserve=false) noexcept;
private:
 static constexpr int size=4096;
 std::array<float,size> ring_{};
 uint64_t written_=0;
 double phase_=0,shift_=0,period_=240,blend_=0;
 double fastEnergy_=0,slowEnergy_=0,transientHold_=0;
 LiveEnvelope envelope_{};
 bool envelopeActive_=false;
 double read(double delayFrames) const noexcept;
};
}
