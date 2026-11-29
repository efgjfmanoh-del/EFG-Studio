#include "dsp_pitch.h"
#include <algorithm>
#include <cmath>
namespace efg {
Pitch estimatePitch(const float* input,int count) noexcept {
 if(!input||count!=pitchWindow)return {};
 std::array<float,pitchWindow> x{};
 double mean=0,energy=0;
 for(int i=0;i<count;++i){if(!std::isfinite(input[i]))return {};mean+=input[i];}
 mean/=count;
 for(int i=0;i<count;++i){x[i]=static_cast<float>(input[i]-mean);energy+=double(x[i])*x[i];}
 if(std::sqrt(energy/count)<.005)return {};
 // Real neighbouring lags at both boundaries. Compare interpolated local maxima,
 // not raw integer-lag scores: rounding penalizes short fundamental periods.
 std::array<double,116> scores{};
 for(int lag=7;lag<=115;++lag){
  double cross=0,e1=0,e2=0;
  for(int i=0;i<count-lag;++i){const double a=x[i],b=x[i+lag];cross+=a*b;e1+=a*a;e2+=b*b;}
  scores[lag]=e1*e2>1e-12?cross/std::sqrt(e1*e2):0;
 }
 struct Peak{double period=0,score=0;};
 std::array<Peak,107> peaks{};int n=0;double best=0;
 for(int lag=8;lag<=114;++lag){
  const double left=scores[lag-1],center=scores[lag],right=scores[lag+1];
  if(center<left||center<right)continue;
  const double den=left-2*center+right;
  const double off=std::abs(den)>1e-8?std::clamp(.5*(left-right)/den,-.5,.5):0;
  const double strength=std::clamp(center-.25*(left-right)*off,0.,1.);
  peaks[n++]={lag+off,strength};best=std::max(best,strength);
 }
 if(best<.7)return {};
 // High periodicity allows a stricter octave guard; noisy frames keep the
 // previous tolerance so that long accidental multiples are not preferred.
 const double ratio=best>.985?.975:best>.96?.95:.92;
 const double threshold=std::max(.7,best*ratio);
 for(int i=0;i<n;++i)if(peaks[i].score>=threshold)
  return {pitchRate/peaks[i].period,peaks[i].score};
 return {};
}
}
