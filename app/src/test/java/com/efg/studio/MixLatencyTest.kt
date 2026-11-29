package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import org.junit.Test
import org.junit.Assert.*

class MixLatencyTest {
 private fun tune(id:String)=Inserts.newSlot(id,Inserts.Kind.TUNE).copy(mix=0f)
 @Test fun graphAlignsOnlyActivePaths(){
  val s=MixRack.State().edit(1){it.copy(inserts=listOf(tune("a")),sends=mapOf(2 to 1f,0 to 1f))}.edit(2){it.copy(inserts=listOf(tune("b")))}.edit(3){it.copy(inserts=listOf(tune("unused")))}
  val direct=BooleanArray(MixRack.COUNT).apply{this[0]=true;this[1]=true;this[2]=true}
  val p=MixLatency.plan(s,direct)
  assertEquals(1536,p.master);assertEquals(768,p.direct[2]);assertEquals(1536,p.direct[0]);assertEquals(768,p.edges[1][0]);assertEquals(-1,p.output[3])
  val bypass=MixLatency.plan(s.edit(1){it.copy(fxBypass=true)},direct)
  assertEquals(768,bypass.master)
 }
 @Test fun trackAndRoutedBusImpulsesAlign(){
  val rack=MixRack.State().assign("v",1).edit(1){it.copy(inserts=listOf(tune("bus")),sends=mapOf(2 to 1f))}.edit(2){it.copy(inserts=listOf(tune("group")))}
  val state=LiveDsp.Snapshot(mapOf("v" to LiveDsp.Control(gain=1f,inserts=listOf(tune("track"))),"beat" to LiveDsp.Control(gain=1f)),rack=rack)
  LiveDsp.Mixer(listOf("v","beat"),256).use{m->
   m.prepare(state);assertEquals(2304,m.nominalLatencyFrames)
   val data=Array(2){FloatArray(256)};val out=ShortArray(512);val timeline=ShortArray(3072)
   for(b in 0 until 12){data.forEach{it.fill(0f)};if(b==0){data[0][0]=1000f;data[1][0]=2000f};m.render(data,data,256,state,-1,false,out);for(j in 0 until 256)timeline[b*256+j]=out[j*2]}
   assertEquals(3000,timeline[2304].toInt());assertEquals(1,timeline.count{it.toInt()!=0})
  }
 }
 @Test fun microphoneDoesNotDelayBeat(){
  val state=LiveDsp.Snapshot(mapOf("beat" to LiveDsp.Control(gain=1f),"mic" to LiveDsp.Control(gain=1f,inserts=listOf(tune("track")))),monitor=true)
  LiveDsp.Mixer(listOf("beat","mic"),256).use{m->val data=Array(2){FloatArray(256)};data[0][0]=1000f;val out=ShortArray(512);m.render(data,data,256,state,1,true,out);assertEquals(0,m.nominalLatencyFrames);assertEquals(1000,out[0].toInt())}
 }
 @Test fun detectorDelayAndBypass(){
  val s=MixRack.State().edit(1){it.copy(inserts=listOf(tune("sc")),sends=emptyMap())}.edit(2){it.copy(sidechain=1)}
  val active=BooleanArray(MixRack.COUNT).apply{this[1]=true;this[2]=true}
  val p=MixLatency.plan(s,active);assertEquals(768,p.direct[2]);assertEquals(0,p.side[2])
  val q=MixLatency.plan(s.edit(1){it.copy(fxBypass=true)},active);assertEquals(0,q.master)
 }
 @Test fun externalCompressorDetectorFollowsPrecedingTune(){
  val comp=Inserts.newSlot("comp",Inserts.Kind.COMP).copy(a=-30f,b=10f,attack=.1f,release=10f)
  val tune=tune("tune")
  val delay=LiveTuneShift.DELAY
  val actual=FloatArray(4096);val expected=FloatArray(actual.size)
  val unaligned=FloatArray(actual.size)
  fun voice(frame:Int)=if(frame in 0..127)4000f else 0f
  fun trigger(frame:Int)=if(frame in 0..63)20000f else 0f
  Inserts.Chain().use{chain->Inserts.Chain().use{reference->Inserts.Chain().use{wrong->
   for(at in actual.indices step 256){
    val dry=FloatArray(256){voice(at+it)};val dryR=dry.copyOf()
    val detector=FloatArray(256){trigger(at+it)};val detectorCopy=detector.copyOf()
    chain.process(listOf(tune,comp),dry,dryR,256,detectorL=detector,detectorR=detector)
    val delayed=FloatArray(256){voice(at+it-delay)};val delayedR=delayed.copyOf()
    val aligned=FloatArray(256){trigger(at+it-delay)}
    val wrongL=delayed.copyOf();val wrongR=delayed.copyOf()
    reference.process(listOf(comp),delayed,delayedR,256,detectorL=aligned,detectorR=aligned)
    wrong.process(listOf(comp),wrongL,wrongR,256,detectorL=detector,detectorR=detector)
    dry.copyInto(actual,at);delayed.copyInto(expected,at);wrongL.copyInto(unaligned,at)
    assertArrayEquals(detectorCopy,detector,0f)
   }
  }}}
  assertArrayEquals(expected,actual,.001f)
  assertTrue(actual[delay+40]<unaligned[delay+40]*.6f)
 }
 @Test fun bypassOrReorderClearsObsoleteDetectorDelay(){
  val comp=Inserts.newSlot("comp",Inserts.Kind.COMP).copy(a=-30f,b=10f,attack=.1f,release=10f)
  val tune=tune("t")
  for(reordered in listOf(listOf(tune.copy(enabled=false),comp),listOf(comp,tune))){
   Inserts.Chain().use{chain->
    val silent=FloatArray(256);val trigger=FloatArray(256){20000f}
    chain.process(listOf(tune,comp),silent,silent.copyOf(),256,detectorL=trigger,detectorR=trigger)
    val voice=FloatArray(256){4000f}
    chain.process(reordered,voice,voice.copyOf(),256,detectorL=trigger,detectorR=trigger)
    assertTrue(chain.reductionDb("comp")>10f)
   }
  }
 }
 @Test fun exportRemovesCommonDelayWithoutChangingDeclaredLength(){
  val dir=Files.createTempDirectory("pdc").toFile()
  try{
   val a=File(dir,"a.wav");val b=File(dir,"b.wav");val out=File(dir,"out.wav")
   for((file,value) in listOf(a to 1000,b to 2000))RandomAccessFile(file,"rw").use{f->Wav.header(f,1,2048);val raw=ByteArray(4096);PcmSamples.write(raw,0,value.toFloat(),16);f.write(raw)}
   Wav.mix(listOf(Wav.Track(a,1f,0f,inserts=listOf(tune("a")),id="a"),Wav.Track(b,1f,0f,id="b")),out)
   assertEquals(2048+FxSuite.tailFrames(listOf(tune("a"))),Wav.info(out).frames)
   RandomAccessFile(out,"r").use{f->f.seek(Wav.info(out).offset);val raw=ByteArray(4);f.readFully(raw);assertEquals(3000f,PcmSamples.read(raw,0,16),.01f)}
  }finally{dir.deleteRecursively()}
 }
}
