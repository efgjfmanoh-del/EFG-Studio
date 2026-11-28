package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*
class IntegratedDawTest{
 @Test fun analogCurvesPreserveSmallSignalAndBoundPeaks(){
  for(mode in 3..5){
   assertEquals(.001f,AnalogColor.sample(.001f,4f,mode),.0001f)
   assertTrue(abs(AnalogColor.sample(.9f,4f,mode))<.9f)
   assertEquals(0f,AnalogColor.sample(0f,4f,mode),.0001f)
  }
 }
 @Test fun alignmentRejectsSilenceAndFindsDelayedTransients(){
  val a=DoubleArray(300){i->if(i%37 in 0..3&&i%53<40).5 else .02}
  val b=DoubleArray(300){i->if(i>=7)a[i-7]else .02}
  val m=VocalAlign.match(a,b)!!
  assertEquals(7*VocalAlign.HOP,m.lagFrames)
  assertNull(VocalAlign.match(DoubleArray(300),DoubleArray(300)))
 }
 @Test fun frozenRenderPreservesSourceAndLength(){
  val src=File.createTempFile("freeze-source",".wav");val dst=File.createTempFile("freeze-result",".wav")
  try{
   RandomAccessFile(src,"rw").use{w->Wav.header(w,1,4800);repeat(4800){val x=(sin(2*PI*440*it/48000)*4000).toInt();w.write(x and 255);w.write((x shr 8) and 255)}}
   val before=src.readBytes()
   val n=TrackFreeze.render(Wav.Track(src,1f,0f,trimIn=100,trimOut=100,inserts=emptyList()),dst,4800)
   assertEquals(4600,n);assertEquals(2,Wav.info(dst).channels);assertArrayEquals(before,src.readBytes())
  }finally{src.delete();dst.delete()}
 }
}
