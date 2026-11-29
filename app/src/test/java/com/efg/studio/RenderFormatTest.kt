package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RenderFormatTest{
 @Test fun quantizationAndDither(){
  val bytes=ByteArray(4)
  RenderEncoder(RenderFormat.PCM24,false).write(bytes,0,.5f)
  assertEquals(.5f,PcmSamples.read(bytes,0,24),0f)
  RenderEncoder(RenderFormat.PCM16,false).write(bytes,0,.5f)
  assertEquals(1f,PcmSamples.read(bytes,0,16),0f)
  val encoder=RenderEncoder(RenderFormat.PCM16,true,Random(42))
  val samples=IntArray(12000){encoder.write(bytes,0,0f);PcmSamples.read(bytes,0,16).toInt()}
  assertTrue(samples.all{it in -1..1})
  assertTrue(samples.any{it==-1}&&samples.any{it==1})
  assertTrue(kotlin.math.abs(samples.average())<.03)
 }
 @Test fun sharedGraphKeepsSub16BitAndFloatHeadroom(){
  val dir=kotlin.io.path.createTempDirectory().toFile()
  try{
   val input=File(dir,"input.wav")
   RandomAccessFile(input,"rw").use{f->Wav.header(f,1,2,24);val b=ByteArray(6);PcmSamples.write(b,0,.25f,24);PcmSamples.write(b,3,16000f,24);f.write(b)}
   val track=Wav.Track(input,1f,-1f)
   val before=input.readBytes()
   val pcm=File(dir,"24.wav");Wav.mix(listOf(track),pcm,format=RenderFormat.PCM24)
   val info=Wav.info(pcm);assertEquals(24,info.bits);assertEquals(2,info.frames)
   assertEquals(.25f,PcmSamples.read(pcm.readBytes(),info.offset.toInt(),24),0f)
   val legacy=File(dir,"16.wav");Wav.mix(listOf(track),legacy);assertEquals(0f,PcmSamples.read(legacy.readBytes(),44,16),0f)
   val float=File(dir,"float.wav")
   Wav.mix(listOf(track,track.copy(id="b"),track.copy(id="c")),float,format=RenderFormat.FLOAT32)
   val all=float.readBytes();val b=ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN)
   assertEquals(all.size-8,b.getInt(4));assertEquals(3,b.getShort(20).toInt())
   assertEquals("fact",String(all,38,4,Charsets.US_ASCII));assertEquals(2,b.getInt(46))
   assertEquals("data",String(all,50,4,Charsets.US_ASCII));assertEquals(16,b.getInt(54))
   assertEquals(.75f/32768f,b.getFloat(58),0f)
   assertEquals(48000f/32768f,b.getFloat(66),0f)
   assertArrayEquals(before,input.readBytes())
  }finally{dir.deleteRecursively()}
 }
}
