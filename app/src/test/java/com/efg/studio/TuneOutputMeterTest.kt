package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class TuneOutputMeterTest{
 @Test fun measuresIndependentPitchAndRejectsSilence(){
  for(hz in listOf(82.41,110.0,220.0,226.0,440.0,740.0)){
   val x=FloatArray(TuneOutputMeter.FRAMES){(3000*sin(2*PI*hz*it/48000)+1200*sin(4*PI*hz*it/48000)).toFloat()}
   val r=TuneOutputMeter.measure(x,x)!!
   assertTrue("frequency "+hz+" got "+r.hz,abs(1200*log2(r.hz/hz))<15)
  }
  val silence=FloatArray(TuneOutputMeter.FRAMES);assertNull(TuneOutputMeter.measure(silence,silence))
  val noise=FloatArray(TuneOutputMeter.FRAMES){kotlin.random.Random(it).nextFloat()*2000-1000}
  assertNull(TuneOutputMeter.measure(noise,noise))
 }
 @Test fun verifiesActualNativeInsertOutputAndBypass(){
  val hz=226.0
  val s=TuneInsert.character(Inserts.newSlot("v",Inserts.Kind.TUNE),TuneInsert.Character.HARD)
  val y=FloatArray(48000)
  Inserts.Chain().use{c->
   for(at in y.indices step 256){
    val n=minOf(256,y.size-at);val l=FloatArray(n){(7000*sin(2*PI*hz*(at+it)/48000)).toFloat()};val r=l.copyOf()
    c.process(listOf(s),l,r,n);l.copyInto(y,at)
   }
  }
  val raw=FloatArray(TuneOutputMeter.FRAMES){(7000*sin(2*PI*hz*it/48000)).toFloat()}
  val before=TuneOutputMeter.measure(raw,raw)!!
  val tail=y.copyOfRange(y.size-TuneOutputMeter.FRAMES,y.size)
  val after=TuneOutputMeter.measure(tail,tail)!!
  assertTrue(abs(after.hz-220)<abs(before.hz-220))
  assertTrue("measured output "+after.hz,abs(after.hz-220)<2.5)
  Inserts.Chain().use{c->val l=raw.copyOf();val r=l.copyOf();c.process(listOf(s.copy(enabled=false)),l,r,l.size);assertArrayEquals(raw,l,0f)}
 }
}
