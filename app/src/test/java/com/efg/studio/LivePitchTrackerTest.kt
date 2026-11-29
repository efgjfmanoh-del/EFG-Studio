package com.efg.studio
import kotlin.math.*
import org.junit.Test
import org.junit.Assert.*
class LivePitchTrackerTest{
 @Test fun streamingCadenceAndPitch(){
  val t=LivePitchTracker();var at=0
  fun feed(n:Int,f:Double){val x=FloatArray(n){i->(10000*sin(2*PI*f*(at+i)/48000)).toFloat()};t.push(x,n);at+=n}
  feed(2399,220.0);assertNull(t.reading);assertEquals(0L,t.analyses)
  feed(1,220.0);assertEquals(1L,t.analyses);assertEquals(220.0,t.reading!!.hz,2.0);assertEquals(1200L,t.reading!!.inputFrame)
  feed(1199,220.0);assertEquals(1L,t.analyses);feed(1,220.0);assertEquals(2L,t.analyses)
  repeat(40){feed(137,330.0)};assertEquals(330.0,t.reading!!.hz,3.0)
  t.push(FloatArray(4800),4800);assertNull(t.reading)
  t.reset();assertEquals(0L,t.analyses);assertNull(t.reading)
 }
 @Test fun nonFiniteResets(){val t=LivePitchTracker();t.push(FloatArray(2400){(10000*sin(2*PI*220*it/48000)).toFloat()},2400);assertNotNull(t.reading);t.push(floatArrayOf(Float.NaN),1);assertNull(t.reading)}
}
