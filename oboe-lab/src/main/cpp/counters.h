#pragma once
#include <atomic>
#include <cstdint>
#include <algorithm>
struct Counters {
 std::atomic<int64_t> frames{0}, calls{0};
 std::atomic<int> peak{0};
 void input(const int16_t* pcm,int n) noexcept {
  int p=0;for(int i=0;i<n;i++){int v=pcm[i];p=std::max(p,v<0?-v:v);}
  int old=peak.load();while(old<p&&!peak.compare_exchange_weak(old,p)){}
  frames.fetch_add(n);calls.fetch_add(1);
 }
 void output(int16_t* pcm,int n) noexcept {
  std::fill_n(pcm,n*2,int16_t{0});frames.fetch_add(n);calls.fetch_add(1);
 }
};
