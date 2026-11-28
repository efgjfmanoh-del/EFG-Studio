package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.*
import org.junit.Test

class StreamingOptimizationTest{
 @Test fun cacheMatchesDirectReadsAcrossWindowsAndSeeks(){
  val file=File.createTempFile("pcm-window",".bin")
  try{
   val source=ByteArray(70000){((it*31 xor (it ushr 4)) and 255).toByte()}
   file.writeBytes(source)
   RandomAccessFile(file,"r").use{f->
    val window=PcmReadWindow(f,44,source.size.toLong(),16384)
    val out=ByteArray(1024)
    repeat(32){i->val at=44+i*1024;window.read(at.toLong(),out,1024);assertArrayEquals(source.copyOfRange(at,at+1024),out)}
    assertEquals(2L,window.fills)
    for(at in listOf(16380,60000,44,68976,34000)){
     window.read(at.toLong(),out,1024);assertArrayEquals(source.copyOfRange(at,at+1024),out)
    }
    val short=ByteArray(13);window.read(69987,short,13);assertArrayEquals(source.copyOfRange(69987,70000),short)
    try{window.read(69990,short,13);fail("read past PCM end")}catch(_:IllegalArgumentException){}
   }
  }finally{file.delete()}
 }
 @Test fun cachedRoutingUpdatesOnSnapshotChange(){
  val e=LiveDsp.Mixer(listOf("v"),256)
  val pcm=arrayOf(FloatArray(256){2000f})
  val out=ShortArray(512)
  val base=LiveDsp.Snapshot(mapOf("v" to LiveDsp.Control(gain=1f)))
  repeat(5){e.render(pcm,pcm,256,base,-1,false,out);assertTrue(out.all{it.toInt()==2000})}
  val changed=base.copy(rack=base.rack.assign("v",2).edit(2){it.copy(gain=.5f)})
  e.render(pcm,pcm,256,changed,-1,false,out);assertEquals(1000,out.last().toInt())
  e.render(pcm,pcm,256,changed,-1,false,out);assertTrue(out.all{it.toInt()==1000})
  e.render(pcm,pcm,256,base,-1,false,out);assertTrue(out.all{it.toInt()==2000})
 }
 @Test fun bypassTapIsExactAndReenabledProcessorIsFresh(){
  val chain=Inserts.Chain()
  val enabled=Inserts.newSlot("gate",Inserts.Kind.GATE)
  val l=FloatArray(256){10f};val r=l.copyOf()
  chain.process(listOf(enabled),l,r,256)
  val dry=FloatArray(256){500f};val a=dry.copyOf();val b=dry.copyOf()
  val tap=Inserts.Chain.Tap("gate",FloatArray(256),FloatArray(256),FloatArray(256),FloatArray(256))
  chain.process(listOf(enabled.copy(enabled=false)),a,b,256,tap)
  assertTrue(tap.found);assertArrayEquals(dry,a,0f);assertArrayEquals(dry,tap.preL,0f);assertArrayEquals(dry,tap.postL,0f);assertEquals(0f,chain.reductionDb("gate"),0f)
  val expected=dry.copyOf();val expectedR=dry.copyOf()
  Inserts.Chain().process(listOf(enabled),expected,expectedR,256)
  chain.process(listOf(enabled),a,b,256)
  assertArrayEquals(expected,a,0f);assertArrayEquals(expectedR,b,0f)
 }
}
