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
 efg::StereoQueue<256> s;constexpr int count=200000;
 std::thread producer([&]{for(int i=0;i<count;++i){int16_t p[]={static_cast<int16_t>(i%30000),static_cast<int16_t>(-(i%30000))};while(!s.push(p,1,128))std::this_thread::yield();}});
 for(int i=0;i<count;){int16_t p[14];unsigned n=s.pop(p,7);if(!n){std::this_thread::yield();continue;}for(unsigned j=0;j<n;++j,++i){check(p[2*j]==i%30000&&p[2*j+1]==-(i%30000));}for(unsigned j=2*n;j<14;++j)check(p[j]==0);}
 producer.join();check(s.queued()==0);std::cout<<"FIFO regression: 200000 stereo frames ordered; wrap, limits, underflow zero-fill passed\n";
}
