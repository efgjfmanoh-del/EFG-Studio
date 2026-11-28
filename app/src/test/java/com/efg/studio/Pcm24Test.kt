package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.*
import org.junit.Test
class Pcm24Test {
 @Test fun samplesKeepLowBitsAndSign(){
  val raw=ByteArray(3)
  for(v in listOf(-8388608,-257,-1,0,1,257,8388607)){
   PcmSamples.write(raw,0,v/256f,24)
   assertEquals(v/256f,PcmSamples.read(raw,0,24),0f)
  }
 }
 @Test fun wav24OddLengthAndWaveform(){
  val f=File.createTempFile("pcm24",".wav")
  try{
   RandomAccessFile(f,"rw").use{out->Wav.header(out,1,3,24);val b=ByteArray(9);PcmSamples.write(b,0,-16384f,24);PcmSamples.write(b,3,.00390625f,24);PcmSamples.write(b,6,8192f,24);out.write(b);PcmSamples.pad(out,3,3)}
   val info=Wav.info(f);assertEquals(24,info.bits);assertEquals(3,info.frames);assertEquals(54L,f.length())
   assertEquals(.5f,Wav.peaks(f,1).single(),0f)
   assertEquals(16384,ClipGain.peak(f,0,0))
   assertEquals(-.5f,Waveform.read(f).bounds(0,3).first,0f)
  }finally{f.delete()}
 }
 @Test fun adaptiveOnlyIncreasesAfterDropouts(){
  assertEquals(256,AudioBufferConfig.nextStable(0,0))
  assertEquals(256,AudioBufferConfig.nextStable(256,-1))
  assertEquals(512,AudioBufferConfig.nextStable(256,1))
  assertEquals(2048,AudioBufferConfig.nextStable(2048,5))
 }
}
