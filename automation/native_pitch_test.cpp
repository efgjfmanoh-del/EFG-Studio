#include "dsp_pitch.h"
#include <array>
#include <algorithm>
#include <chrono>
#include <cmath>
#include <iostream>
#include <limits>
#include <vector>
#include <cstdlib>
using namespace efg;
void check(bool ok,const char* label){if(!ok){std::cerr<<"FAIL "<<label<<'\n';std::exit(1);}}
int main(){
 constexpr double pi=3.14159265358979323846;
 std::array<float,pitchWindow> x{};
 check(estimatePitch(x.data(),pitchWindow).hz==0,"silence");
 check(estimatePitch(x.data(),pitchWindow-1).hz==0,"length");
 x[5]=std::numeric_limits<float>::quiet_NaN();check(estimatePitch(x.data(),pitchWindow).hz==0,"NaN");
 std::vector<double> errors;
 for(double f:{85.,110.,146.83,220.,261.63,330.,440.,550.,660.,800.}){
  for(double phase:{0.,.5,1.2}){
   for(int i=0;i<pitchWindow;++i)x[i]=float(.1+.35*std::sin(2*pi*f*i/pitchRate+phase)+.08*std::sin(4*pi*f*i/pitchRate+phase));
   const auto r=estimatePitch(x.data(),pitchWindow);
   check(r.hz>0&&r.confidence>.7,"voiced");
   const double cents=std::abs(1200*std::log2(r.hz/f));
   errors.push_back(cents);check(cents<20,"pitch error <20 cents");
  }
 }
 std::sort(errors.begin(),errors.end());const double median=errors[errors.size()/2];check(median<5,"median <5 cents");
 unsigned state=12345;for(auto& a:x){state=1664525u*state+1013904223u;a=float((double(state)/4294967295.)-.5);}
 check(estimatePitch(x.data(),pitchWindow).hz==0,"noise");
 for(int i=0;i<pitchWindow;++i)x[i]=float(.4*std::sin(2*pi*220*i/pitchRate));
 std::vector<double> times;times.reserve(1000);volatile double sink=0;
 for(int i=0;i<1000;++i){auto a=std::chrono::steady_clock::now();sink+=estimatePitch(x.data(),pitchWindow).hz;auto b=std::chrono::steady_clock::now();times.push_back(std::chrono::duration<double,std::milli>(b-a).count());}
 std::sort(times.begin(),times.end());
 std::cout<<"synthetic_cases="<<errors.size()<<" median_cents="<<median<<" max_cents="<<errors.back()<<" host_p99_ms="<<times[989]<<" checksum="<<sink<<'\n';
}
