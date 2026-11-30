#include "dsp_live_shift.h"
#include <algorithm>
#include <cmath>
namespace efg {
namespace {constexpr double pi=3.14159265358979323846;}
void LiveEnvelope::reset() noexcept {
 dryLow_.fill(0);wetLow_.fill(0);dryEnergy_.fill(0);wetEnergy_.fill(0);gain_.fill(1);goal_.fill(1);count_=0;
}
double LiveEnvelope::process(double dry,double wet,double strength) noexcept {
 // Approximate 350, 700, 1400, 2800, 5600 Hz one-pole bands at 48 kHz.
 constexpr std::array<double,5> poles{.955218,.912434,.832535,.693115,.480409};
 constexpr double energyAlpha=.0006942;
 std::array<double,6> d{},w{};
 for(unsigned j=0;j<5;++j){
  dryLow_[j]+=(1-poles[j])*(dry-dryLow_[j]);wetLow_[j]+=(1-poles[j])*(wet-wetLow_[j]);
  d[j]=dryLow_[j]-(j?dryLow_[j-1]:0);w[j]=wetLow_[j]-(j?wetLow_[j-1]:0);
 }
 d[5]=dry-dryLow_[4];w[5]=wet-wetLow_[4];
 double de=0,we=0;
 for(unsigned j=0;j<6;++j){
  dryEnergy_[j]+=energyAlpha*(d[j]*d[j]-dryEnergy_[j]);wetEnergy_[j]+=energyAlpha*(w[j]*w[j]-wetEnergy_[j]);
  de+=dryEnergy_[j];we+=wetEnergy_[j];
 }
 if(++count_%64==0){
  for(unsigned j=0;j<6;++j){
   goal_[j]=1;
   if(de>1024&&we>1024&&dryEnergy_[j]>de*.015&&wetEnergy_[j]>we*.015)
    goal_[j]=std::clamp(std::pow((dryEnergy_[j]/de)/(wetEnergy_[j]/we),.25),.794328,1.258925);
  }
 }
 double delta=0;
 for(unsigned j=0;j<6;++j){gain_[j]+=.001*(goal_[j]-gain_[j]);delta+=w[j]*(gain_[j]-1);}
 return wet+std::clamp(strength,0.,1.)*delta;
}
void LiveShift::reset() noexcept {ring_.fill(0);written_=0;phase_=0;shift_=0;period_=240;blend_=0;fastEnergy_=0;slowEnergy_=0;transientHold_=0;envelope_.reset();envelopeActive_=false;}
double LiveShift::read(double d) const noexcept {
 const double p=static_cast<double>(written_)-d;
 if(p<0)return 0;
 const auto i=static_cast<uint64_t>(p);const double f=p-i;
 const double a=ring_[i&(size-1)],b=ring_[(i+1)&(size-1)];
 return a+(b-a)*f;
}
void LiveShift::process(const float* in,float* out,int n,double hz,double semitones,double speedMs,bool preserve) noexcept {
 if(!in||!out||n<=0)return;
 const bool voiced=std::isfinite(hz)&&hz>=75&&hz<=850&&std::isfinite(semitones);
 const double goal=voiced?std::clamp(semitones,-2.,2.):0.;
 const double targetPeriod=voiced?48000./hz:period_;
 const double speed=std::isfinite(speedMs)?std::clamp(speedMs,.5,250.):60.;
 const double alpha=1-std::exp(-1/(48*speed));
 if(preserve!=envelopeActive_){envelope_.reset();envelopeActive_=preserve;}
 const double wet=voiced&&std::abs(goal)>.005?1.:0.;
 for(int i=0;i<n;++i){
  const float sample=std::isfinite(in[i])?in[i]:0.f;
  ring_[written_&(size-1)]=sample;
  period_+=(targetPeriod-period_)*.002;
  shift_+=(goal-shift_)*alpha;
  // Faster voiced transition for Hard Tune; retain a short anti-click crossfade.
  blend_+=(wet-blend_)*(speedMs<=5.? .015 : .003);
  const double span=2*period_;
  // Max moving offset = 640 samples (75Hz), leaving >=128 causal samples.
  phase_+=(1-std::exp2(shift_/12))/span;
  phase_-=std::floor(phase_);
  const double other=phase_>=.5?phase_-.5:phase_+.5;
  const double w=.5-.5*std::cos(2*pi*phase_);
  const double a=read(delay+(phase_-.5)*span),b=read(delay+(other-.5)*span);
  const double dry=read(delay);
  // Natural modes protect short energy attacks on the aligned dry signal.
  // Hard Tune remains unchanged; a decaying hold avoids abrupt switching.
  const double e=dry*dry;
  fastEnergy_+=.035*(e-fastEnergy_);slowEnergy_+=.0007*(e-slowEnergy_);
  const double onset=(slowEnergy_>256&&fastEnergy_>slowEnergy_*5)?1.:0.;
  transientHold_=std::max(onset,transientHold_*.9985);
  const double effectiveBlend=blend_*(speedMs>15.?1.-.35*transientHold_:1.);
  const double shifted=dry+(a*w+b*(1-w)-dry)*effectiveBlend;
  const double result=preserve?envelope_.process(dry,shifted,effectiveBlend):shifted;
  out[i]=static_cast<float>(std::clamp(result,-32768.,32767.));
  ++written_;
 }
}
}
