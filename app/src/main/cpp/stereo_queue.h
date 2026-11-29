#pragma once
#include <array>
#include <atomic>
#include <algorithm>
#include <cstdint>
namespace efg {
template<unsigned N,unsigned Channels=2,typename Sample=int16_t> class StereoQueue {
 static_assert(N>0&&(N&(N-1))==0);
 static_assert(Channels==1||Channels==2);
 static_assert(std::atomic<uint32_t>::is_always_lock_free);
 std::array<Sample,N*Channels> samples_{};
 alignas(64) std::atomic<uint32_t> write_{0};
 alignas(64) std::atomic<uint32_t> read_{0};
public:
 unsigned push(const Sample* src,unsigned frames,unsigned limit=N) noexcept {
  const auto w=write_.load(std::memory_order_relaxed),r=read_.load(std::memory_order_acquire);
  const unsigned used=w-r,cap=std::min(limit,N),n=std::min(frames,cap>used?cap-used:0u);
  for(unsigned i=0;i<n;++i){const auto k=((w+i)&(N-1))*Channels;for(unsigned ch=0;ch<Channels;++ch)samples_[k+ch]=src[Channels*i+ch];}
  write_.store(w+n,std::memory_order_release);return n;
 }
 unsigned pop(Sample* dst,unsigned frames) noexcept {
  const auto r=read_.load(std::memory_order_relaxed),w=write_.load(std::memory_order_acquire);
  const unsigned n=std::min(frames,w-r);
  for(unsigned i=0;i<n;++i){const auto k=((r+i)&(N-1))*Channels;for(unsigned ch=0;ch<Channels;++ch)dst[Channels*i+ch]=samples_[k+ch];}
  std::fill(dst+Channels*n,dst+Channels*frames,0);read_.store(r+n,std::memory_order_release);return n;
 }
 unsigned queued() const noexcept {const auto r=read_.load(std::memory_order_acquire);return write_.load(std::memory_order_acquire)-r;}
};
}
