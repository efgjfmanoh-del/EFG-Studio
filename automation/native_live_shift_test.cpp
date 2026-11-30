#include "dsp_live_shift.h"
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdlib>
#include <iostream>
#include <limits>
#include <vector>
using namespace efg;
constexpr double pi=3.14159265358979323846;
void check(bool ok,const char* s){if(!ok){std::cerr<<"FAIL "<<s<<'\n';std::exit(1);}}
double power(const std::vector<float>& x,double f){double a=0,b=0;for(size_t i=12000;i<x.size();++i){const double p=2*pi*f*i/48000;a+=x[i]*std::cos(p);b+=x[i]*std::sin(p);}return a*a+b*b;}
int main(){
 LiveShift p;
 std::vector<float> x(48000),y(x.size()),z(x.size());
 x[0]=1234;p.process(x.data(),y.data(),x.size(),0,0,60);
 check(y[LiveShift::delay]==1234&&std::count_if(y.begin(),y.end(),[](float a){return a!=0;})==1,"nominal dry delay");
 for(double hz:{75.,220.,850.})for(double semi:{-1.,1.}){
  for(size_t i=0;i<x.size();++i)x[i]=float(8000*std::sin(2*pi*hz*i/48000));
  p.reset();p.process(x.data(),y.data(),x.size(),hz,semi,5);
  const double ratio=power(y,hz*std::exp2(semi/12))/std::max(1.,power(y,hz));
  std::cout<<"shift hz="<<hz<<" semi="<<semi<<" target/source_power="<<ratio<<'\n';
  check(ratio>4,"target power");
  p.reset();for(size_t at=0;at<x.size();){const auto n=std::min<size_t>(137,x.size()-at);p.process(x.data()+at,z.data()+at,n,hz,semi,5);at+=n;}
  check(y==z,"block invariance");
  check(std::all_of(y.begin(),y.end(),[](float a){return std::isfinite(a)&&a>=-32768&&a<=32767;}),"finite range");
 }
 p.reset();std::fill(x.begin(),x.end(),0);x[10]=std::numeric_limits<float>::quiet_NaN();
 p.process(x.data(),y.data(),x.size(),0,0,60);check(std::all_of(y.begin(),y.end(),[](float a){return a==0;}),"nan/reset");
 // Controlled envelope coloration: low/high balance must move toward dry.
 LiveEnvelope eq;
 for(size_t i=0;i<x.size();++i){
  const double low=std::sin(2*pi*220*i/48000),high=std::sin(2*pi*3520*i/48000);
  x[i]=float(1000*low+500*high);y[i]=float(500*low+1000*high);
  z[i]=float(eq.process(x[i],y[i],1));
 }
 const double before=power(y,220)/power(y,3520),after=power(z,220)/power(z,3520);
 check(after>before*1.05&&after<4.,"envelope spectral direction");
 std::cout<<"envelope low/high power ratio before="<<before<<" after="<<after<<'\n';
 p.reset();p.process(x.data(),y.data(),x.size(),220,0,60,true);
 for(size_t i=LiveShift::delay;i<x.size();++i)check(y[i]==x[i-LiveShift::delay],"envelope zero shift identity");
 p.reset();p.process(x.data(),y.data(),x.size(),220,1,5,true);
 p.reset();for(size_t at=0;at<x.size();){const auto n=std::min<size_t>(137,x.size()-at);p.process(x.data()+at,z.data()+at,n,220,1,5,true);at+=n;}
 check(y==z,"envelope block invariance");
 check(std::all_of(y.begin(),y.end(),[](float a){return std::isfinite(a)&&a>=-32768&&a<=32767;}),"envelope finite");
 // Natural transient protection must not modify unvoiced audio or add delay.
 p.reset();std::fill(x.begin(),x.end(),0);x[2000]=12000;
 p.process(x.data(),y.data(),x.size(),0,0,60,true);
 check(y[2000+LiveShift::delay]==12000&&std::count_if(y.begin(),y.end(),[](float a){return a!=0;})==1,"natural transient dry identity");
 std::vector<double> times;times.reserve(2000);
 for(int i=0;i<256;++i)x[i]=float(8000*std::sin(2*pi*220*i/48000));
 p.reset();for(int i=0;i<2000;++i){const auto a=std::chrono::steady_clock::now();p.process(x.data(),y.data(),256,220,1,5,true);const auto b=std::chrono::steady_clock::now();times.push_back(std::chrono::duration<double,std::milli>(b-a).count());}
 std::sort(times.begin(),times.end());const double p99=times[1979];check(p99<2.0,"host block budget");
 std::cout<<"live_shift host_p99_ms="<<p99<<" block_frames=256 nominal_delay_frames="<<LiveShift::delay<<" block_invariance=passed\n";
}
