package com.efg.studio
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
class CausalPitchChoiceTest{
 @Test fun ambiguousOctavesUseContinuityButClearChangesWin(){
  val ambiguous=doubleArrayOf(220.0,440.0,220.0,440.0)
  // 60% vs 40% remains decisive even with bounded continuity.
  assertEquals(220.0,ambiguous[CausalPitchChoice.choose(ambiguous,440.0)],0.0)
  val close=doubleArrayOf(220.0,220.0,440.0,220.0)
  assertEquals(440.0,close[CausalPitchChoice.choose(close,440.0)],0.0)
  assertEquals(220.0,close[CausalPitchChoice.choose(close,220.0)],0.0)
  val leap=doubleArrayOf(440.0,440.0,440.0,440.0)
  assertEquals(440.0,leap[CausalPitchChoice.choose(leap,220.0)],0.0)
  assertEquals(-1,CausalPitchChoice.choose(DoubleArray(4),220.0))
 }
 @Test fun naturalStreamingTracksSustainedPitchAndClearsSilence(){
  val t=LivePitchTracker(hopSamples=80,quietVoice=true);t.stablePitch=true
  var at=0
  fun feed(hz:Double,n:Int){val x=FloatArray(n){val phase=2*PI*hz*(at+it)/48000;(7000*(sin(phase)+.35*sin(2*phase))).toFloat()};t.push(x,n);at+=n}
  feed(220.0,4800);assertEquals(220.0,t.reading!!.hz,2.0)
  feed(440.0,4800);assertEquals(440.0,t.reading!!.hz,3.0)
  t.push(FloatArray(4800),4800);assertNull(t.reading)
  feed(165.0,4800);assertEquals(165.0,t.reading!!.hz,2.0)
  t.stablePitch=false;feed(330.0,4800);assertEquals(330.0,t.reading!!.hz,3.0)
 }
}
