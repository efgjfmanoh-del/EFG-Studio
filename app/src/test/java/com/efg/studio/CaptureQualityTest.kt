package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class CaptureQualityTest{
 @Test fun sourcePolicyKeepsLegacyAndReportsFallback(){
  val mic=CaptureQuality.Mode.MIC;val raw=CaptureQuality.Mode.RAW;val voice=CaptureQuality.Mode.VOICE
  assertEquals(listOf(mic),CaptureQuality.candidates(mic,true))
  assertEquals(listOf(raw,voice),CaptureQuality.candidates(raw,true))
  assertEquals(listOf(voice),CaptureQuality.candidates(voice,true))
  assertEquals(listOf(voice),CaptureQuality.candidates(raw,false))
  assertEquals(mic,CaptureQuality.mode("unknown"))
 }
 @Test fun clippingAndPeakDoNotChangeSamples(){
  val m=CaptureQuality.Meter();val pcm=shortArrayOf(-32768,32767,123,-123,0)
  val copy=pcm.copyOf();m.capture(pcm,pcm.size)
  val s=m.snapshot();assertEquals(5L,s.samples);assertEquals(2L,s.clipped);assertEquals(1f,s.peak,.0001f);assertArrayEquals(copy,pcm)
 }
 @Test fun rmsAndDcDoNotModifyPcm(){
  val pcm=shortArrayOf(-16384,16384,-16384,16384);val before=pcm.copyOf();val m=CaptureQuality.Meter();m.capture(pcm,pcm.size)
  assertEquals(.5,m.snapshot().rms,1e-9);assertEquals(0.0,m.snapshot().dc,1e-9);assertArrayEquals(before,pcm)
  val high=FloatArray(8){8192f};val copy=high.copyOf();val f=CaptureQuality.Meter();f.captureFloat(high,high.size)
  assertEquals(.25,f.snapshot().rms,1e-9);assertEquals(.25,f.snapshot().dc,1e-9);assertArrayEquals(copy,high,0f)
 }
 @Test fun renderedStereoMeterCountsOnlySubmittedSamples(){
  val pcm=shortArrayOf(16384,-16384,32767,-32768);val original=pcm.copyOf();val m=CaptureQuality.Meter();m.capture(pcm,2);val s=m.snapshot();assertEquals(2L,s.samples);assertEquals(.5,s.rms,1e-9);assertEquals(0L,s.clipped);assertArrayEquals(original,pcm)
 }
 @Test fun timingPercentilesAndDeadline(){
  val m=CaptureQuality.Meter();repeat(95){m.work(900_000,256)};repeat(4){m.work(3_000_000,256)};m.work(8_000_000,256)
  val s=m.snapshot();assertEquals(100L,s.blocks);assertEquals(1L,s.overBudget);assertEquals(1.0,s.p95Ms,.0001);assertEquals(3.1,s.p99Ms,.0001);assertEquals(8.0,s.maxMs,.0001)
 }
}
