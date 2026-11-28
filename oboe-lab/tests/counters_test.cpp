#include "../src/main/cpp/counters.h"
#include <cassert>
int main(){Counters c;int16_t in[]={0,32767,-32768,128};c.input(in,4);assert(c.frames==4&&c.calls==1&&c.peak==32768);int16_t out[]={1,2,3,4,5,6};c.output(out,3);for(int16_t s:out)assert(s==0);assert(c.frames==7&&c.calls==2&&c.peak==32768);}
