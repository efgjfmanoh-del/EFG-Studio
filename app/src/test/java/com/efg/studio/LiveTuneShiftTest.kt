package com.efg.studio
import kotlin.math.*
import org.junit.Test
import org.junit.Assert.*
class LiveTuneShiftTest{
 private fun power(x:FloatArray,from:Int,hz:Double):Double{var a=0.0;var b=0.0;for(i in from until x.size){val p=2*PI*hz*i/48000;a+=x[i]*cos(p);b+=x[i]*sin(p)};return a*a+b*b}
 @Test fun shiftsBothDirections(){
  for(semitones in listOf(-1.0,1.0)){
   val x=FloatArray(48000){(8000*sin(2*PI*220*it/48000)).toFloat()}
   val original=x.copyOf();val y=FloatArray(x.size);val engine=LiveTuneShift()
   engine.process(x,y,x.size,220.0,semitones,5f)
   val target=220*2.0.pow(semitones/12)
   assertTrue(power(y,12000,target)>power(y,12000,220.0)*4)
   assertArrayEquals(original,x,0f);assertTrue(y.all{it.isFinite()&&abs(it)<=32768});engine.close()
  }
 }
 @Test fun unvoicedDelayAndReset(){
  val x=FloatArray(4096);x[0]=1000f;val y=FloatArray(x.size);val engine=LiveTuneShift()
  engine.process(x,y,x.size,null,0.0,60f)
  assertEquals(1000f,y[LiveTuneShift.DELAY],0f);assertEquals(1,y.count{it!=0f})
  engine.reset();engine.process(FloatArray(4096),y,y.size,null,0.0,60f);assertTrue(y.all{it==0f});engine.close()
 }
}
