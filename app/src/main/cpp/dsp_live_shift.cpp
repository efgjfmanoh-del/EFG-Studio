#include "dsp_live_shift.h"
#include <algorithm>
#include <cmath>
namespace efg {
namespace {constexpr double pi=3.14159265358979323846;}
void LiveShift::reset() noexcept {ring_.fill(0);written_=0;phase_=0;shift_=0;period_=240;blend_=0;}
double LiveShift::read(double d) const noexcept {
 const double p=static_cast<double>(written_)-d;
 if(p<0)return 0;
 const auto i=static_cast<uint64_t>(p);const double f=p-i;
 const double a=ring_[i&(size-1)],b=ring_[(i+1)&(size-1)];
 return a+(b-a)*f;
}
void LiveShift::process(const float* in,float* out,int n,double hz,double semitones,double speedMs) noexcept {
 if(!in||!out||n<=0)return;
 const bool voiced=std::isfinite(hz)&&hz>=75&&hz<=850&&std::isfinite(semitones);
 const double goal=voiced?std::clamp(semitones,-2.,2.):0.;
 const double targetPeriod=voiced?48000./hz:period_;
 const double speed=std::isfinite(speedMs)?std::clamp(speedMs,5.,250.):60.;
 const double alpha=1-std::exp(-1/(48*speed));
 const double wet=voiced&&std::abs(goal)>.005?1.:0.;
 for(int i=0;i<n;++i){
  const float sample=std::isfinite(in[i])?in[i]:0.f;
  ring_[written_&(size-1)]=sample;
  period_+=(targetPeriod-period_)*.002;
  shift_+=(goal-shift_)*alpha;
  blend_+=(wet-blend_)*.003;
  const double span=2*period_;
  // Max moving offset = 640 samples (75Hz), leaving >=128 causal samples.
  phase_+=(1-std::exp2(shift_/12))/span;
  phase_-=std::floor(phase_);
  const double other=phase_>=.5?phase_-.5:phase_+.5;
  const double w=.5-.5*std::cos(2*pi*phase_);
  const double a=read(delay+(phase_-.5)*span),b=read(delay+(other-.5)*span);
  const double dry=read(delay);
  out[i]=static_cast<float>(std::clamp(dry+(a*w+b*(1-w)-dry)*blend_,-32768.,32767.));
  ++written_;
 }
}
}
