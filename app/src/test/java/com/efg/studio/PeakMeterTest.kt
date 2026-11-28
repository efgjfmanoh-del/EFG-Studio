package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class PeakMeterTest{
 @Test fun segmentedDisplayNeverLightsAboveMeasuredValue(){
  assertEquals(0,PeakMeter.segmentCount(0f,20))
  assertEquals(14,PeakMeter.segmentCount(10f.pow(-18f/20f),20))
  assertEquals(17,PeakMeter.segmentCount(10f.pow(-8.4f/20f),20))
  assertEquals(20,PeakMeter.segmentCount(1f,20))
  assertEquals(20,PeakMeter.segmentCount(2f,20))
 }
 @Test fun pcmReferenceAndHeldPeak(){
  val m=PeakMeter.Accumulator()
  m.add(32768f*10f.pow(-18f/20f),0f)
  m.add(32768f*10f.pow(-6f/20f),0f)
  val a=m.read();assertEquals(-6f,PeakMeter.db(a.peak),.001f)
  m.add(32768f*.1f,0f);val b=m.read()
  assertEquals(-20f,PeakMeter.db(b.peak),.001f);assertEquals(-6f,PeakMeter.db(b.held),.001f)
  assertFalse(b.alarm);assertEquals(0f,m.read().peak,.001f)
 }
 @Test fun distinguishesInputRailFloatOverAndOutputClipping(){
  val input=PeakMeter.Accumulator(rawInput=true);input.add(32767f,0f);assertTrue(input.read().alarm)
  val internal=PeakMeter.Accumulator(floatStage=true);internal.add(32768f,0f);assertFalse(internal.read().alarm)
  internal.add(65536f,0f);assertTrue(internal.read().alarm);assertTrue(internal.read().alarm)
  val master=PeakMeter.Accumulator();master.add(32767f,-32768f);assertFalse(master.read().alarm)
  master.add(32768f,0f);assertTrue(master.read().alarm)
 }
 @Test fun mixerTracksAndSummedMasterMeasureActualSamples(){
  val ids=listOf("beat","vocal");val mixer=LiveDsp.Mixer(ids,4)
  val state=LiveDsp.Snapshot(ids.associateWith{LiveDsp.Control(gain=1f)})
  val l=arrayOf(FloatArray(4){8192f},FloatArray(4){8192f})
  mixer.render(l,l,4,state,-1,false,ShortArray(8))
  val frame=mixer.peakFrame()
  assertEquals(-12.0412f,PeakMeter.db(frame.tracks.getValue("beat").peak),.001f)
  assertEquals(-12.0412f,PeakMeter.db(frame.tracks.getValue("vocal").peak),.001f)
  assertEquals(-6.0206f,PeakMeter.db(frame.master!!.peak),.001f)
  assertFalse(frame.master!!.alarm)
 }
}
