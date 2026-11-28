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

 @Test fun allSixteenRackChannelsHaveIndependentStereoWindowsAndHold(){
  val ids=(1..16).map{"track$it"}
  val mixer=LiveDsp.Mixer(ids,4)
  val state=LiveDsp.Snapshot(ids.associateWith{LiveDsp.Control(gain=1f)},rack=MixRack.State(assignments=ids.mapIndexed{i,id->id to i+1}.toMap()))
  val left=Array(16){i->FloatArray(4){(i+1)*128f}}
  val right=Array(16){i->FloatArray(4){(i+1)*64f}}
  val zero=Array(16){FloatArray(4)}
  mixer.render(left,right,4,state,-1,false,ShortArray(8))
  mixer.render(zero,zero,4,state,-1,false,ShortArray(8))
  val f=mixer.peakFrame()
  assertEquals(17,f.rack.size);assertEquals(f.master,f.rack[0])
  for(i in 1..16){
   assertEquals(i*128f/32768f,f.rack[i].left,.000001f)
   assertEquals(i*64f/32768f,f.rack[i].right,.000001f)
   assertEquals(f.rack[i].left,f.rack[i].held,.000001f);assertFalse(f.rack[i].alarm)
  }
  val cleared=mixer.peakFrame()
  for(i in 1..16){assertEquals(0f,cleared.rack[i].peak,0f);assertEquals(f.rack[i].held,cleared.rack[i].held,0f)}
  assertTrue(LiveDsp.Mixer(ids,4).peakFrame().rack.all{it.held==0f&&!it.alarm})
 }
 @Test fun rackPostFaderRoutingMuteAndInternalOver(){
  val state=MixRack.State().edit(1){it.copy(sends=mapOf(2 to .5f))}.edit(2){it.copy(gain=.5f)}.edit(3){it.copy(mute=true)}.edit(16){it.copy(sends=emptyMap())}
  val e=MixRack.Engine(4);e.begin(state,4,"","")
  e.add(1,0,16384f,8192f);e.add(3,0,30000f,30000f);e.add(16,0,65536f,32768f);e.process(state,4)
  val values=e.readPeakWindow(PeakMeter.Reading())
  assertEquals(.5f,values[1].left,0f);assertEquals(.125f,values[2].left,0f);assertEquals(.0625f,values[2].right,0f)
  assertEquals(0f,values[3].peak,0f);assertEquals(2f,values[16].left,0f);assertTrue(values[16].alarm)
  assertFalse(values[1].alarm);assertTrue(e.readPeakWindow(PeakMeter.Reading())[16].alarm)
 }
}
