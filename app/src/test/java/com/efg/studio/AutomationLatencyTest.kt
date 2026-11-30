package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class AutomationLatencyTest {
 @Test fun alignedAutomationUsesOriginalSampleTime(){
  val tune=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(mix=0f)
  val rack=MixRack.State().edit(0){it.copy(gainAutomation=listOf(MixAutomation.Point(0,0f),MixAutomation.Point(100,1f)))}
  val state=LiveDsp.Snapshot(mapOf("v" to LiveDsp.Control(gain=1f,inserts=listOf(tune))),rack=rack)
  LiveDsp.Mixer(listOf("v"),256).use{m->
   val data=arrayOf(FloatArray(256));val out=ShortArray(512)
   val sampleAt=2400;val expectedAt=sampleAt+LiveTuneShift.DELAY
   var heard=0;var atFound=-1
   for(at in 0 until 4096 step 256){data[0].fill(0f);if(sampleAt in at until at+256)data[0][sampleAt-at]=10000f
    m.render(data,data,256,state,-1,false,out,timelineFrame=at)
    for(j in 0 until 256)if(out[j*2].toInt()!=0){heard=out[j*2].toInt();atFound=at+j}
   }
   assertEquals(expectedAt,atFound);assertEquals(5000,heard)
  }
 }
 @Test fun busAutomationFollowsLocalLatency(){
  val tune=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(mix=0f)
  val rack=MixRack.State().edit(1){it.copy(inserts=listOf(tune),gainAutomation=listOf(MixAutomation.Point(0,0f),MixAutomation.Point(100,1f)))}
  val active=BooleanArray(MixRack.COUNT).apply{this[1]=true}
  val plan=MixLatency.plan(rack,active)
  MixRack.Engine(256).use{e->
   var heard=0f
   for(at in 0 until 4096 step 256){e.begin(rack,256,"","",plan);if(2400 in at until at+256)e.add(1,2400-at,10000f,10000f);e.process(rack,256,timelineFrame=at);if(3168 in at until at+256)heard=e.left(3168-at)}
   assertEquals(5000f,heard,.01f)
  }
 }
}
