package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.*
import org.junit.Test
class WaveformTest {
 @Test fun readsSignedStereoExtremaAndPartialBin(){
  val file=File.createTempFile("waveform",".wav")
  try{
   RandomAccessFile(file,"rw").use{f->Wav.header(f,2,257);for(i in 0 until 257){val values=if(i==129)intArrayOf(-32768,20000)else if(i==256)intArrayOf(-400,300)else intArrayOf(0,0);for(v in values){f.write(v and 255);f.write((v shr 8) and 255)}}}
   val w=Waveform.read(file)
   assertEquals(3,w.low.size);assertEquals(0,w.high[0].toInt());assertEquals(-32768,w.low[1].toInt());assertEquals(20000,w.high[1].toInt());assertEquals(-400,w.low[2].toInt());assertEquals(300,w.high[2].toInt())
   assertEquals(-1f,w.bounds(128,256).first,.0001f);assertEquals(20000/32768f,w.bounds(128,256).second,.0001f)
   val v=Waveform.viewport(w,128,1,-100f,200f,100)!!
   assertEquals(0f,v.left,.001f);assertEquals(100f,v.right,.001f);assertTrue(v.low.all{it == -1f});assertTrue(v.high.all{it==20000/32768f})
   assertNull(Waveform.viewport(w,0,0,200f,10f,100))
  }finally{file.delete()}
 }
 @Test fun silenceIsNotArtificiallyAmplified(){
  val w=Waveform.Envelope(256,shortArrayOf(0,0),shortArrayOf(0,0))
  val c=Waveform.viewport(w,0,0,0f,400f,400)!!
  assertTrue(c.low.all{it==0f});assertTrue(c.high.all{it==0f})
 }
 @Test fun zoomOutAggregatesRealPeaks(){
  val w=Waveform.Envelope(512,shortArrayOf(0,-1000,-2000,0),shortArrayOf(0,1000,4000,0))
  val c=Waveform.viewport(w,0,0,0f,1f,1)!!
  assertEquals(-2000/32768f,c.low[0],.0001f);assertEquals(4000/32768f,c.high[0],.0001f)
 }
}
