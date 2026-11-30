package com.efg.studio
/** Increment-based detection. Counter resets establish a new baseline. Rate limit preserves bounded I/O. */
class AudioIncidentCounters {
 private var xr=0;private var fifo=0;private var over=0L;private var clipped=0L
 private var severeMax=0.0
 private var last=Long.MIN_VALUE;private val pending=linkedSetOf<String>()
 fun observe(xruns:Int,lost:Int,overBudget:Long,blocks:Long,clipCount:Long,elapsedMs:Long,maxMs:Double=0.0,blockFrames:Int=256,sampleRate:Int=48000):List<String>{
  if(xruns>=0){if(xruns>xr)pending.add("transport_xrun");xr=xruns}
  if(lost>fifo)pending.add("capture_fifo_loss");fifo=lost
  if(overBudget>over&&blocks>=20&&overBudget>blocks/20)pending.add("processing_over_budget");over=overBudget
  // One severe spike is actionable even if the cumulative overload fraction is low.
  if(blockFrames>0&&sampleRate>0&&maxMs.isFinite()&&maxMs>severeMax&&maxMs>=2.0*blockFrames*1000.0/sampleRate)pending.add("processing_deadline_spike")
  severeMax=if(maxMs.isFinite())maxMs.coerceAtLeast(0.0)else severeMax
  if(clipCount>clipped)pending.add("input_clipping");clipped=clipCount
  if(pending.isEmpty()||(last!=Long.MIN_VALUE&&elapsedMs-last<1000L))return emptyList()
  last=elapsedMs;return pending.toList().also{pending.clear()}
 }
}
