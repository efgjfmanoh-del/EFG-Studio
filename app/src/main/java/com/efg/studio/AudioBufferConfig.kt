package com.efg.studio

/** Requested software buffers, not measured end-to-end latency. PCM16 at 48 kHz. */
object AudioBufferConfig {
 val choices=listOf(0,128,256,512,1024,2048)
 const val RATE=48000
 fun normalize(frames:Int)=if(frames in choices)frames else 0
 fun block(frames:Int)=if(normalize(frames)==128)128 else 256
 fun requested(frames:Int)=if(normalize(frames)==0)1024 else normalize(frames)
 fun allocationBytes(frames:Int,minBytes:Int,channels:Int):Int{
  require(minBytes>0&&channels in 1..2)
  return maxOf(minBytes,requested(frames)*channels*2)
 }
 fun nextStable(frames:Int,xruns:Int):Int{val current=if(frames==0)256 else normalize(frames).takeIf{it>0}?:256;return if(xruns>0)choices.firstOrNull{it>current}?:current else current}
 fun milliseconds(frames:Int,rate:Int=RATE):Double{
  require(frames>=0&&rate>0);return frames*1000.0/rate
 }
 data class Actual(val requested:Int,val block:Int,val input:Int?,val output:Int,val capacity:Int,val rate:Int,val lowLatency:Boolean,val queued:Int?)
}
