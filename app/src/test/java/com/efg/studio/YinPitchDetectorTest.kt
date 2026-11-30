package com.efg.studio

import kotlin.math.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class YinPitchDetectorTest{
 @Test fun fundamentalWithDominantSecondHarmonicAndMissingFundamental(){
  val detector=YinPitchDetector()
  for(hz in listOf(82.41,110.0,147.0,226.0,330.0,440.0,740.0)){
   for(fundamental in listOf(.15,0.0)){
    val samples=DoubleArray(400){i->val p=2*PI*hz*i/8000; .10*(fundamental*sin(p)+sin(2*p)+.65*sin(3*p))}
    val before=samples.copyOf()
    val r=detector.estimate(samples)!!
    assertTrue("Expected "+hz+" got "+r.first,abs(1200*log2(r.first/hz))<25)
    assertTrue(r.second>=.84)
    assertArrayEquals(before,samples,0.0)
   }
  }
 }
 @Test fun quietSignalsSilenceNoiseAndInvalid(){
  val d=YinPitchDetector()
  val quiet=DoubleArray(400){.002*sin(2*PI*226*it/8000)}
  assertEquals(226.0,d.estimate(quiet)!!.first,1.0)
  assertNull(d.estimate(DoubleArray(400)))
  assertNull(d.estimate(DoubleArray(400){.1}))
  val rng=Random(72);assertNull(d.estimate(DoubleArray(400){rng.nextDouble(-.1,.1)}))
  quiet[23]=Double.NaN;assertNull(d.estimate(quiet))
 }
 @Test fun streamingTuneUsesYinAtExistingCadence(){
  val t=LivePitchTracker(hopSamples=80,quietVoice=true)
  val hz=147.0
  val x=FloatArray(2880){i->val p=2*PI*hz*i/48000;(8000*(sin(2*p)+.65*sin(3*p))).toFloat()}
  val before=x.copyOf()
  t.push(x,2400);assertEquals(1L,t.analyses);assertEquals(hz,t.reading!!.hz,2.0)
  t.push(x.copyOfRange(2400,2880),480);assertEquals(2L,t.analyses);assertEquals(hz,t.reading!!.hz,2.0)
  assertArrayEquals(before,x,0f)
  t.push(FloatArray(4800),4800);assertNull(t.reading)
 }
}
