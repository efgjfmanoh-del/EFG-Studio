package com.efg.studio

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class HardTuneRegressionTest{
 private fun power(x:FloatArray,from:Int,to:Int,hz:Double):Double{var a=0.0;var b=0.0;for(i in from until to){val p=2*PI*hz*i/48000;a+=x[i]*cos(p);b+=x[i]*sin(p)};return a*a+b*b}
 @Test fun hardModeUsesActualNativeCorrectionOnQuietAndLoudNotes(){
  val base=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(a=0f,b=TuneCorrection.Scale.MAJOR.ordinal.toFloat(),c=0f,blend=.1f)
  val hard=TuneInsert.character(base,TuneInsert.Character.HARD)
  assertEquals(1f,hard.mix,0f);assertEquals(1f,hard.blend,0f);assertEquals(0f,TuneInsert.settings(hard).speedMs,0f)
  for((hz,amp) in listOf(226.0 to 8000.0,228.0 to 100.0,255.0 to 5000.0)){
   val target=440*2.0.pow((TuneCorrection.targetMidi(69+12*log2(hz/440),TuneInsert.settings(hard))-69)/12.0)
   val n=48000;val y=FloatArray(n)
   Inserts.Chain().use{chain->
    for(at in 0 until n step 256){val count=min(256,n-at);val l=FloatArray(count){(amp*sin(2*PI*hz*(at+it)/48000)).toFloat()};val r=l.copyOf();chain.process(listOf(hard),l,r,count);l.copyInto(y,at)}
    val reading=chain.tuneReading("t")!!;assertTrue(abs(reading.inputHz-hz)<2);assertTrue(abs(reading.correctionCents)>15)
   }
   assertTrue("target $target input $hz",power(y,12000,n,target)>power(y,12000,n,hz)*4)
  }
 }
 @Test fun silenceDoesNotClaimTuning(){
  val hard=TuneInsert.character(Inserts.newSlot("t",Inserts.Kind.TUNE),TuneInsert.Character.HARD)
  Inserts.Chain().use{chain->repeat(20){val l=FloatArray(256);val r=l.copyOf();chain.process(listOf(hard),l,r,256);assertTrue(l.all{it==0f})};assertNull(chain.tuneReading("t"))}
 }
}
