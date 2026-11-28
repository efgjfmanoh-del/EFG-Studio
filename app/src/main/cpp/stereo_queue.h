#pragma once
#include <array>
#include <atomic>
#include <algorithm>
#include <cstdint>
namespace efg {
template<unsigned N> class StereoQueue {
 static_assert(N>0&&(N&(N-1))==0);
 static_assert(std::atomic<uint32_t>::is_always_lock_free);
 std::array<int16_t,N*2> samples_{};
 alignas(64) std::atomic<uint32_t> write_{0};
 alignas(64) std::atomic<uint32_t> read_{0};
public:
 unsigned push(const int16_t* src,unsigned frames,unsigned limit=N) noexcept {
  const auto w=write_.load(std::memory_order_relaxed),r=read_.load(std::memory_order_acquire);
  const unsigned used=w-r,cap=std::min(limit,N),n=std::min(frames,cap>used?cap-used:0u);
  for(unsigned i=0;i<n;++i){const auto k=((w+i)&(N-1))*2;samples_[k]=src[2*i];samples_[k+1]=src[2*i+1];}
  write_.store(w+n,std::memory_order_release);return n;
 }
 unsigned pop(int16_t* dst,unsigned frames) noexcept {
  const auto r=read_.load(std::memory_order_relaxed),w=write_.load(std::memory_order_acquire);
  const unsigned n=std::min(frames,w-r);
  for(unsigned i=0;i<n;++i){const auto k=((r+i)&(N-1))*2;dst[2*i]=samples_[k];dst[2*i+1]=samples_[k+1];}
  std::fill(dst+2*n,dst+2*frames,0);read_.store(r+n,std::memory_order_release);return n;
 }
 unsigned queued() const noexcept {const auto r=read_.load(std::memory_order_acquire);return write_.load(std::memory_order_acquire)-r;}
};
}
