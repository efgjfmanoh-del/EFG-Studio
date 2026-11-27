package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class TuneTest{
 private fun tone(hz:Double,n:Int=48000)=FloatArray(n){i->(.5*sin(2*PI*hz*i/48000)).toFloat()}
 @Test fun findsMonophonicPitch(){
  assertEquals(220.0,Tune.detect(tone(220.0))!!.hz,2.0)
  assertEquals(440.0,Tune.detect(tone(440.0))!!.hz,3.0)
  assertNull(Tune.detect(FloatArray(8192)))
 }
 @Test fun mapsScaleAndCorrectsStableTone(){
  // A minor, pitch between A3 and B3: snap to A3.
  assertEquals(220.0,Tune.target(230.0,9,Tune.Scale.MINOR),.001)
  val input=tone(230.0)
  val corrected=Tune.correctStable(input,9,Tune.Scale.MINOR)
  assertEquals(input.size,corrected.size)
  assertEquals(220.0,Tune.detect(corrected,16000)!!.hz,4.0)
  assertTrue(corrected.all{it.isFinite()&&abs(it)<=1f})
 }
 @Test fun unvoicedAndBypassPreserveSource(){
  val silence=FloatArray(16000)
  assertArrayEquals(silence,Tune.correctStable(silence,0,Tune.Scale.MAJOR),0f)
  val input=tone(230.0)
  assertArrayEquals(input,Tune.correctStable(input,9,Tune.Scale.MINOR,0.0),0f)
 }
}
