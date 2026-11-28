package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class LiveMonitorTest {
 @Test fun dryBypassesTrackAndRackAndDoesNotDoubleMonitor(){
  val rack=MixRack.State().assign("mic",1).edit(1){it.copy(gain=0f)}
  val state=LiveDsp.Snapshot(mapOf("mic" to LiveDsp.Control(gain=0f)),rack=rack,monitor=true,monitorDry=true)
  val e=LiveDsp.Mixer(listOf("mic"),256);val x=arrayOf(FloatArray(256){4000f});val out=ShortArray(512)
  e.render(x,x,256,state,0,true,out);assertTrue(out.all{it.toInt()==1000})
  e.render(x,x,256,state,0,false,out);assertTrue(out.all{it.toInt()==0})
 }
 @Test fun processedMonitorFollowsChannelAndOffSilencesMic(){
  val rack=MixRack.State().assign("mic",1).edit(1){it.copy(gain=.5f)}
  val state=LiveDsp.Snapshot(mapOf("mic" to LiveDsp.Control(gain=.5f)),rack=rack,monitor=true)
  val e=LiveDsp.Mixer(listOf("mic"),256);val x=arrayOf(FloatArray(256){4000f});val out=ShortArray(512)
  e.render(x,x,256,state,0,true,out);assertTrue(out.all{it.toInt()==1000})
  e.render(x,x,256,state,0,false,out);assertTrue(out.all{it.toInt()==0})
 }
}
