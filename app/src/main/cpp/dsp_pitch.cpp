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
 std::array<double,116> scores{};
 int best=8;
 for(int lag=8;lag<=114;++lag){
  double cross=0,e1=0,e2=0;
  for(int i=0;i<count-lag;++i){const double a=x[i],b=x[i+lag];cross+=a*b;e1+=a*a;e2+=b*b;}
  scores[lag]=e1*e2>1e-12?cross/std::sqrt(e1*e2):0;
  if(scores[lag]>scores[best])best=lag;
 }
 const double peak=scores[best];if(peak<.7)return {};
 int lag=best;
 for(int i=9;i<=113;++i){if(scores[i]>=std::max(.7,peak*.92)&&scores[i]>=scores[i-1]&&scores[i]>=scores[i+1]){lag=i;break;}}
 const double left=scores[lag-1],center=scores[lag],right=scores[lag+1],den=left-2*center+right;
 const double offset=std::abs(den)>1e-8?std::clamp(.5*(left-right)/den,-.5,.5):0;
 return {pitchRate/(lag+offset),std::clamp(center,0.,1.)};
}
}
