package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class LiveDspTest {
 @Test fun prewarmPreservesFirstBlockAndStatefulTail(){
  val n=256;val ids=listOf("voice")
  val slots=listOf(Inserts.newSlot("eq",Inserts.Kind.EQ),Inserts.newSlot("delay",Inserts.Kind.DELAY),Inserts.newSlot("reverb",Inserts.Kind.REVERB))
  val state=LiveDsp.Snapshot(mapOf("voice" to LiveDsp.Control(gain=.7f,inserts=slots)))
  val cold=LiveDsp.Mixer(ids,n);val warm=LiveDsp.Mixer(ids,n)
  try{warm.prewarm(state);val a=ShortArray(n*2);val b=ShortArray(n*2)
   repeat(30){k->val input=arrayOf(FloatArray(n){j->if(k==0&&j==0)12000f else 0f});cold.render(input,input,n,state,-1,false,a);warm.render(input,input,n,state,-1,false,b);assertArrayEquals(a,b)}
  }finally{cold.close();warm.close()}
 }
 @Test fun liveParametersAndDryMic(){
  val n=256;val a=Array(2){FloatArray(n){10000f}};val b=Array(2){a[it].copyOf()};val original=a[1].copyOf();val out=ShortArray(n*2)
  val mixer=LiveDsp.Mixer(listOf("beat","mic"),n)
  val state=LiveDsp.Snapshot(mapOf("beat" to LiveDsp.Control(gain=1f,pan=-1f),"mic" to LiveDsp.Control(gain=1f,pan=1f)))
  mixer.render(a,b,n,state,1,false,out)
  assertEquals(10000,out[out.size-2].toInt());assertEquals(0,out.last().toInt())
  mixer.render(a,b,n,state,1,true,out)
  assertEquals(10000,out.last().toInt())
  val changed=state.copy(channels=state.channels+("mic" to LiveDsp.Control(gain=.5f,pan=1f,drive=.7f)))
  mixer.render(a,b,n,changed,1,true,out)
  assertNotEquals(10000,out.last().toInt());assertArrayEquals(original,a[1],0f)
 }
 @Test fun sidechainAndMasterInLiveBlocks(){
  val n=256;val a=Array(2){FloatArray(n){14000f}};val out=ShortArray(n*2);val mixer=LiveDsp.Mixer(listOf("beat","mic"),n)
  val state=LiveDsp.Snapshot(mapOf("beat" to LiveDsp.Control(gain=1f,pan=-1f,source="mic",duck=1f),"mic" to LiveDsp.Control(gain=1f,pan=1f)))
  repeat(20){mixer.render(a,a,n,state,1,false,out)}
  assertTrue(out[out.size-2].toInt()<5000);assertEquals(0,out.last().toInt())
  val master=state.copy(master=Wav.Master(true,12f,-3f))
  mixer.render(a,a,n,master,1,true,out)
  assertTrue(out.all{abs(it.toInt())<=23200})
 }

 @Test fun clipsOnSameTrackSumBeforeOneNonlinearChain(){
  val ids=listOf("a","b");val mixer=LiveDsp.Mixer(ids,4)
  val slot=Inserts.newSlot("drive",Inserts.Kind.DRIVE)
  val s=LiveDsp.Snapshot(ids.associateWith{LiveDsp.Control(gain=1f,inserts=listOf(slot),trackId="shared")})
  val data=arrayOf(FloatArray(4){5000f},FloatArray(4){5000f});val out=ShortArray(8)
  mixer.render(data,data,4,s,-1,false,out)
  val ref=LiveDsp.Mixer(listOf("one"),4);val sum=arrayOf(FloatArray(4){10000f});val expected=ShortArray(8)
  ref.render(sum,sum,4,LiveDsp.Snapshot(mapOf("one" to LiveDsp.Control(gain=1f,inserts=listOf(slot)))),-1,false,expected)
  assertArrayEquals(expected,out)
  val peaks=mixer.peakFrame().tracks;assertEquals(peaks["a"],peaks["b"])
 }
}
