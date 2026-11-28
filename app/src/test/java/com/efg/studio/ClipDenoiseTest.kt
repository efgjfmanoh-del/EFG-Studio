package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*
class ClipDenoiseTest{
 @Test fun fftRoundTrip(){
  val r=DoubleArray(1024){sin(it*.03)};val original=r.copyOf();val i=DoubleArray(1024)
  ClipDenoise.fft(r,i,false);ClipDenoise.fft(r,i,true);assertArrayEquals(original,r,1e-9)
 }
 @Test fun durationAndBypass(){
  val f=File.createTempFile("noise-src",".wav");val out=File.createTempFile("noise-out",".wav")
  try{
   RandomAccessFile(f,"rw").use{r->Wav.header(r,1,16001);repeat(16001){val v=(1000*sin(it*.03)).roundToInt();r.write(v and 255);r.write((v shr 8) and 255)}}
   val original=f.readBytes();ClipDenoise.render(f,out,0,0f);assertArrayEquals(original,f.readBytes());assertArrayEquals(original,out.readBytes())
   ClipDenoise.render(f,out,0,1f);assertEquals(Wav.info(f),Wav.info(out));assertTrue(ClipGain.peak(out,0,0)<ClipGain.peak(f,0,0))
  }finally{f.delete();out.delete()}
 }
}
