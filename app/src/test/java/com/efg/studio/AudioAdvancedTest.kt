package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class AudioAdvancedTest {
 @Test fun loudnessOfToneAndSilence(){
  val tone=OfflineLoudness(1);val silence=OfflineLoudness(1)
  repeat(48000){i->tone.sample(0,0.1*sin(2*PI*1000*i/48000));tone.frame();silence.sample(0,0.0);silence.frame()}
  assertEquals(-23.0,tone.integrated()!!,0.4)
  assertEquals(-20.0,tone.truePeakEstimate()!!,0.2)
  assertNull(silence.integrated());assertNull(silence.truePeakEstimate())
 }
 @Test fun driftNeedsLongObservation(){
  val d=TakeTiming.DriftDiagnostics();d.add(1_000_000_000,100);d.add(2_000_000_000,105);assertNull(d.ppm())
  d.add(11_000_000_000,148);assertEquals(100.0,d.ppm()!!,0.01)
 }
 @Test fun pumpPreservesOrderAcrossPartialReads(){
  var next=0
  val p=CaptureReadPump(8,false,32,readSource={s,_,n->Thread.sleep(2);repeat(n){s[it]=(next++).toShort()};n})
  try{val s=ShortArray(8);val f=FloatArray(8);assertEquals(3,p.read(s,f,3));assertEquals(listOf<Short>(0,1,2),s.take(3));assertEquals(5,p.read(s,f,8));assertEquals(listOf<Short>(3,4,5,6,7),s.take(5))}
  finally{p.requestStop();p.awaitStop()}
 }
}
