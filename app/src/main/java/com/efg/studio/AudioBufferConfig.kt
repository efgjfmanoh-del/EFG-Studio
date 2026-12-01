package com.efg.studio

/** Requested software buffers, not measured end-to-end latency. PCM16 at 48 kHz. */
object AudioBufferConfig {
 val choices=listOf(0,128,256,512,1024,2048)
 const val RATE=48000
 fun normalize(frames:Int)=if(frames in choices)frames else 0
 fun block(frames:Int)=if(normalize(frames)==128)128 else 256
 fun requested(frames:Int)=if(normalize(frames)==0)1024 else normalize(frames)
 fun allocationBytes(frames:Int,minBytes:Int,channels:Int,bytesPerSample:Int=2):Int{
  require(minBytes>0&&channels in 1..2&&bytesPerSample in listOf(2,4))
  return maxOf(minBytes,requested(frames)*channels*bytesPerSample)
 }
 fun nextStable(frames:Int,xruns:Int):Int{val current=if(frames==0)256 else normalize(frames).takeIf{it>0}?:256;return if(xruns>0)choices.firstOrNull{it>current}?:current else current}
 fun adaptiveAllowed(enabled:Boolean,requested:Int,usbOutput:Boolean,manualMs:Int,calibrated:Boolean=false)=enabled&&requested==0&&usbOutput&&manualMs==0&&!calibrated
 fun adaptiveNext(frames:Int,xruns:Int,overBudget:Long,blocks:Long):Int=nextStable(frames,if(xruns>0||(blocks>=20&&overBudget>blocks/20))1 else 0)
 fun captureSafeNext(frames:Int,xruns:Int,inputLoss:Int,overBudget:Long,blocks:Long,maxMs:Double,block:Int):Int {
  val isolated=block>0&&maxMs>=2*milliseconds(block)
  return adaptiveNext(frames,if(xruns>0||inputLoss>0||isolated)1 else xruns,overBudget,blocks)
 }
 fun milliseconds(frames:Int,rate:Int=RATE):Double{
  require(frames>=0&&rate>0);return frames*1000.0/rate
 }
 data class Actual(val requested:Int,val block:Int,val input:Int?,val output:Int,val capacity:Int,val rate:Int,val lowLatency:Boolean,val queued:Int?,val inputXruns:Int?=null,val lostCaptureFrames:Int=0,val captureQueued:Int?=null,val clockOffsetFrames:Int?=null,val clockSpreadFrames:Int?=null,val outputXruns:Int?=null,val outputStarvation:Int?=null)
}
