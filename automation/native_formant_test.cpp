#include "dsp_formant.h"
#include <array>
#include <cmath>
#include <cstdlib>
#include <iostream>
#include <limits>
using namespace efg;
void check(bool b,const char* m){if(!b){std::cerr<<"FAIL "<<m<<'\n';std::exit(1);}}
int main(){
 constexpr int n=formantSize;constexpr double pi=3.14159265358979323846;
 std::array<float,n> a{},b{},d{};
 check(!formantDelta(a.data(),b.data(),d.data()),"silence bypass");
 for(int i=0;i<n;++i)a[i]=b[i]=1000*std::sin(2*pi*20*i/n);
 check(!formantDelta(a.data(),b.data(),d.data()),"identity bypass");for(auto x:d)check(x==0,"identity zero delta");
 a[9]=std::numeric_limits<float>::quiet_NaN();check(!formantDelta(a.data(),b.data(),d.data()),"NaN bypass");
 for(int i=0;i<n;++i){
  double dry=0,wet=0;
  for(int k=12;k<=120;k+=4){const double wave=std::sin(2*pi*k*i/n+.17*k*k);const double low=std::exp(-std::pow((k-28.)/14.,2));dry+=wave*(1.+2.*low);wet+=wave;}
  a[i]=float(350*dry);b[i]=float(350*wet);
 }
 check(formantDelta(a.data(),b.data(),d.data()),"colored spectrum processed");
 double before=0,after=0,highBefore=0,highAfter=0;
 for(int k=16;k<=108;k+=4){
  double orig=0,corrected=0;
  for(int i=0;i<n;++i){const double w=.5-.5*std::cos(2*pi*i/(n-1)),s=std::sin(2*pi*k*i/n+.17*k*k);
   check(std::isfinite(d[i]),"finite output");
   orig+=b[i]*w*s;corrected+=(b[i]*w+d[i])*s;
  }
  if(k<=36){before+=orig*orig;after+=corrected*corrected;}
  if(k>=80){highBefore+=orig*orig;highAfter+=corrected*corrected;}
 }
 const double ratio=std::sqrt((after/highAfter)/(before/highBefore));
 check(ratio>1.08&&ratio<2.1,"relative spectral correction");
 std::cout<<"formant synthetic low/high ratio improvement="<<ratio<<" identity/silence/NaN/finite passed\n";
}
