#include "stereo_queue.h"
#include <thread>
#include <iostream>
#include <cstdlib>
void check(bool v){if(!v){std::cerr<<"FIFO failure\n";std::exit(1);}}
int main(){
 efg::StereoQueue<8> q;int16_t a[]={1,-1,2,-2,3,-3,4,-4,5,-5,6,-6};int16_t b[16]{};
 check(q.push(a,6,4)==4);check(q.queued()==4);check(q.pop(b,3)==3);check(b[4]==3&&b[5]==-3);
 check(q.push(a,6)==6);check(q.pop(b,8)==7);check(b[0]==4&&b[1]==-4&&b[2]==1&&b[13]==-6&&b[14]==0&&b[15]==0);
 check(q.pop(b,8)==0);for(auto x:b)check(x==0);
 efg::StereoQueue<8,1> mono;int16_t mi[]={1,2,3,4,5,6,7,8,9},mo[10]{};
 check(mono.push(mi,9)==8);check(mono.pop(mo,5)==5);for(int i=0;i<5;++i)check(mo[i]==i+1);
 check(mono.push(mi,6)==5);check(mono.pop(mo,10)==8);
 check(mo[0]==6&&mo[2]==8&&mo[3]==1&&mo[7]==5&&mo[8]==0&&mo[9]==0);
 efg::StereoQueue<256,1> input;constexpr int monoCount=100000;
 std::thread capture([&]{for(int i=0;i<monoCount;++i){int16_t p=static_cast<int16_t>(i%30000);while(!input.push(&p,1))std::this_thread::yield();}});
 for(int i=0;i<monoCount;){int16_t p[13];const auto n=input.pop(p,13);if(!n){std::this_thread::yield();continue;}for(unsigned j=0;j<n;++j,++i)check(p[j]==i%30000);}
 capture.join();check(input.queued()==0);std::cout<<"Capture FIFO regression: 100000 mono frames ordered; overflow/partial/wrap passed\n";
 efg::StereoQueue<8,1,float> hi;
 const float f[]={-1.0f,-1.0f/8388608,1.0f/8388608,0.1234567f,8388607.0f/8388608,0.0f};
 float out[8]{};
 check(hi.push(f,6)==6);check(hi.pop(out,5)==5);for(int i=0;i<5;++i)check(out[i]==f[i]);
 check(hi.push(f,6)==6);check(hi.pop(out,8)==7);check(out[0]==f[5]);for(int i=0;i<6;++i)check(out[i+1]==f[i]);check(out[7]==0.0f);
 std::cout<<"Float32 capture FIFO: PCM24 LSB, full scale, wrap and zero-fill preserved\n";
 efg::StereoQueue<256> s;constexpr int count=200000;
 std::thread producer([&]{for(int i=0;i<count;++i){int16_t p[]={static_cast<int16_t>(i%30000),static_cast<int16_t>(-(i%30000))};while(!s.push(p,1,128))std::this_thread::yield();}});
 for(int i=0;i<count;){int16_t p[14];unsigned n=s.pop(p,7);if(!n){std::this_thread::yield();continue;}for(unsigned j=0;j<n;++j,++i){check(p[2*j]==i%30000&&p[2*j+1]==-(i%30000));}for(unsigned j=2*n;j<14;++j)check(p[j]==0);}
 producer.join();check(s.queued()==0);std::cout<<"FIFO regression: 200000 stereo frames ordered; wrap, limits, underflow zero-fill passed\n";
}
