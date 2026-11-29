#include "dsp_formant.h"
#include <array>
#include <complex>
#include <algorithm>
#include <cmath>
namespace efg {
namespace {
constexpr double pi=3.14159265358979323846;
constexpr int N=formantSize;
using Spectrum=std::array<std::complex<double>,N>;
void fft(Spectrum& x,bool inverse) noexcept {
 for(unsigned i=1,j=0;i<N;++i){unsigned bit=N>>1;for(;j&bit;bit>>=1)j^=bit;j^=bit;if(i<j)std::swap(x[i],x[j]);}
 for(int len=2;len<=N;len*=2){
  const auto step=std::polar(1.,(inverse?2.:-2.)*pi/len);
  for(int i=0;i<N;i+=len){std::complex<double> w(1,0);for(int j=0;j<len/2;++j){
   const auto a=x[i+j],b=x[i+j+len/2]*w;x[i+j]=a+b;x[i+j+len/2]=a-b;w*=step;
  }}
 }
 if(inverse)for(auto& a:x)a/=N;
}
double window(int i) noexcept{return std::sqrt(.5-.5*std::cos(2*pi*i/(N-1)));}
void envelope(const Spectrum& x,Spectrum& env) noexcept {
 double maxMag=0;for(const auto& a:x)maxMag=std::max(maxMag,std::abs(a));
 const double floor=std::max(1e-12,maxMag*.001);
 for(int k=0;k<N;++k)env[k]=std::log(std::max(floor,std::abs(x[k])));
 fft(env,true);
 // Smooth log spectrum with low-quefrency cepstral lifter (<=1.5ms at 48k).
 // Not a pitch-dependent harmonic equalizer.
 for(int i=0;i<N;++i){const int q=std::min(i,N-i);const double w=q<=36?1.:q>=72?0.:.5+.5*std::cos(pi*(q-36)/36);env[i]*=w;}
 fft(env,false);
}
}
bool formantDelta(const float* dry,const float* wet,float* delta) noexcept {
 if(!delta)return false;
 std::fill(delta,delta+N,0.f);
 if(!dry||!wet)return false;
 Spectrum a{},b{},ea{},eb{};
 double e1=0,e2=0,diff=0;
 for(int i=0;i<N;++i){
  if(!std::isfinite(dry[i])||!std::isfinite(wet[i]))return false;
  const double w=window(i),x=dry[i]*w/32768.,y=wet[i]*w/32768.;
  a[i]=x;b[i]=y;e1+=x*x;e2+=y*y;diff+=(x-y)*(x-y);
 }
 if(e1/N<1e-6||e2/N<1e-6||diff<e1*1e-8)return false;
 fft(a,false);fft(b,false);envelope(a,ea);envelope(b,eb);
 // Remove global level difference from envelope matching. Only correct broad
 // spectral shape; no automatic loudness gain or changes to the pitch grid.
 const double level=.5*std::log(e1/e2);
 constexpr double maxLog=0.34538776394910684; // +/-3 dB
 for(int k=0;k<N;++k){
  const double hz=std::min(k,N-k)*48000./N;
  const double band=std::clamp((hz-150.)/250.,0.,1.)*std::clamp((6500.-hz)/1500.,0.,1.);
  const double g=std::exp(band*std::clamp(.65*(ea[k].real()-eb[k].real()-level),-maxLog,maxLog));
  b[k]*=g-1.;
 }
 fft(b,true);
 for(int i=0;i<N;++i){const double d=b[i].real()*window(i)*32768.;if(!std::isfinite(d)){std::fill(delta,delta+N,0.f);return false;}delta[i]=static_cast<float>(d);}
 return true;
}
}
