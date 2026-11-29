#include "dsp_pitch.h"
#include <algorithm>
#include <cmath>
namespace efg {
Pitch legacyPitch(const float* input,int count) noexcept {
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

#include <iostream>
#include <cstdlib>
#include <cstdint>
using namespace efg;
void check(bool b,const char* s){if(!b){std::cerr<<"FAIL "<<s<<'\n';std::exit(1);}}
int main(){
 constexpr double pi=3.14159265358979323846;
 const char* names[]={"clean","harmonics","weak-fundamental","noise-low","noise-mid","amplitude","chirp","noise-only"};
 int oldTotal=0,newTotal=0;
 for(int family=0;family<8;++family){
  uint32_t seed=123;int oldBad=0,newBad=0,oldMiss=0,newMiss=0;
  for(double f:{85.,110.,146.83,220.,261.63,330.,440.,550.,660.,800.})for(double phase:{0.,.5,1.2}){
   std::array<float,pitchWindow> x{};
   for(int i=0;i<pitchWindow;++i){
    const double t=double(i)/pitchRate,p=2*pi*f*t+phase,s=std::sin(p);
    auto noise=[&](){seed=1664525u*seed+1013904223u;return double(seed)/4294967296.-.5;};
    double sample=0;
    switch(family){
     case 0:sample=.1+.35*s+.08*std::sin(2*p);break;
     case 1:sample=.12*s+.35*std::sin(2*p)+.24*std::sin(3*p)+.08*std::sin(4*p);break;
     case 2:sample=.035*s+.38*std::sin(2*p)+.04*std::sin(3*p);break;
     case 3:sample=.2*s+.1*std::sin(2*p)+.12*noise();break;
     case 4:sample=.2*s+.1*std::sin(2*p)+.24*noise();break;
     case 5:sample=(.1+.9*i/pitchWindow)*(.35*s+.08*std::sin(2*p));break;
     case 6:sample=.35*std::sin(2*pi*(f*t+f*.015*(t-.025)*(t-.025)/.025)+phase);break;
     case 7:sample=.5*noise();break;
    }
    x[i]=static_cast<float>(sample);
   }
   const auto a=legacyPitch(x.data(),pitchWindow),b=estimatePitch(x.data(),pitchWindow);
   auto wrong=[&](Pitch p){return family==7?p.hz>0:p.hz<=0||std::abs(1200*std::log2(p.hz/f))>35;};
   oldBad+=wrong(a);newBad+=wrong(b);oldMiss+=a.hz<=0;newMiss+=b.hz<=0;
  }
  std::cout<<"pitch-family="<<names[family]<<" baseline_bad="<<oldBad<<" candidate_bad="<<newBad<<" baseline_unvoiced="<<oldMiss<<" candidate_unvoiced="<<newMiss<<'\n';
  check(newBad<=oldBad,"family regression");
  if(family==0||family==5||family==6||family==7)check(newBad==0,"clean/amplitude/chirp/noise gate");
  if(family==2)check(newBad<=3,"weak fundamental octave gate");
  oldTotal+=oldBad;newTotal+=newBad;
 }
 check(newTotal<oldTotal,"overall improvement");
 std::cout<<"pitch-intelligence cases=240 baseline_bad="<<oldTotal<<" candidate_bad="<<newTotal<<'\n';
}
