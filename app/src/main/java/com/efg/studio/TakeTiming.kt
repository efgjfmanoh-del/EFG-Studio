package com.efg.studio
/** Signed manual placement offset; does not modify the dry recording. */
object TakeTiming {
 /** A zero-valued calibration is valid; an explicit project override always wins. */
 fun fixedCalibration(savedMs:Int?,currentMs:Int,manualOverride:Boolean)=!manualOverride&&savedMs!=null&&savedMs==currentMs
 /** First captured frame relative to playback origin. Timestamp clocks must share MONOTONIC. */
 fun timestampOffset(inputFrame:Long,inputNs:Long,outputFrame:Long,outputNs:Long,firstSavedInputFrame:Long):Int?{
  if(inputFrame<0||outputFrame<0||firstSavedInputFrame<0||inputNs<=0||outputNs<=0)return null
  val difference=(inputNs-outputNs).toDouble()*Wav.RATE/1e9-inputFrame+firstSavedInputFrame+outputFrame
  return difference.takeIf{it.isFinite()&&kotlin.math.abs(it)<=Wav.RATE/2}?.let{kotlin.math.round(it).toInt()}
 }
 fun stableOffset(values:List<Int>):Int?{
  if(values.size<3)return null
  val sorted=values.sorted()
  if(sorted.last()-sorted.first()>Wav.RATE/100)return null
  return sorted[sorted.size/2]
 }
 /** Diagnostic only: all observations in the session contribute to the spread. */
 class ClockDiagnostics{
  private var low=Int.MAX_VALUE;private var high=Int.MIN_VALUE
  private var total=0L;private var count=0
  fun add(value:Int){if(value !in -Wav.RATE/2..Wav.RATE/2)return;low=minOf(low,value);high=maxOf(high,value);total+=value;count++}
  fun spread():Int?=if(count>=3)high-low else null
  fun estimate():Int?=if(count>=3&&high-low<=Wav.RATE/100)(total/count).toInt()else null
 }
 /** Diagnostic slope, not resampling or automatic correction. Requires >= 10 seconds. */
 class DriftDiagnostics{
  private var firstNs=0L;private var firstOffset=0;private var lastNs=0L;private var lastOffset=0
  fun add(ns:Long,offset:Int){if(ns<=0||ns<=lastNs)return;if(firstNs==0L){firstNs=ns;firstOffset=offset};lastNs=ns;lastOffset=offset}
  fun ppm():Double?{val elapsed=lastNs-firstNs;if(elapsed<10_000_000_000L)return null;return (lastOffset-firstOffset).toDouble()*1e15/(Wav.RATE*elapsed.toDouble())}
 }
 /** Client-stream clock rate only; never a claim about the physical ADC/DAC rate.
  * Require 10 seconds and monotonic frame/timestamp pairs, reject implausible slopes. */
 class RateDiagnostics{
  private var firstFrame=-1L;private var firstNs=0L;private var lastFrame=-1L;private var lastNs=0L
  fun add(frame:Long,ns:Long){if(frame<0||ns<=0||ns<=lastNs||frame<=lastFrame)return;if(firstFrame<0){firstFrame=frame;firstNs=ns};lastFrame=frame;lastNs=ns}
  fun hz():Double?{val span=lastNs-firstNs;if(span<10_000_000_000L||firstFrame<0)return null;val rate=(lastFrame-firstFrame)*1e9/span;return rate.takeIf{it in Wav.RATE*0.98..Wav.RATE*1.02}}
 }
 data class Placement(val start:Int,val trimIn:Int)
 fun placement(start:Int,frames:Int,manualMs:Int,measured:Int?):Placement{
  require(frames in 1..Wav.MAX_FRAMES)
  val shift=if(measured==null||manualMs!=0)-manualMs.coerceIn(-500,500)*48L else measured.toLong()
  val raw=start.toLong()+shift
  val trim=if(raw<=-frames.toLong())0 else (-raw).coerceIn(0L,(frames-1).toLong()).toInt()
  return Placement(raw.coerceIn(0L,(Wav.MAX_FRAMES-frames+trim).toLong()).toInt(),trim)
 }
 fun correctedStart(start:Int,frames:Int,offsetMs:Int):Int {
  require(frames in 1..Wav.MAX_FRAMES)
  return (start.toLong()-offsetMs.coerceIn(-500,500)*48L).coerceIn(0L,(Wav.MAX_FRAMES-frames).toLong()).toInt()
 }
}
