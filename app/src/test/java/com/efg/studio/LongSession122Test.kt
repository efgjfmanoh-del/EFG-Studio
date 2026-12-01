package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class LongSession122Test {
 @Test fun timeBoundsReachSixtyMinutes(){
  assertEquals(172800000,Wav.MAX_FRAMES)
  assertEquals(3600000,Wav.MAX_MS)
  assertEquals(2700000,TransportReturn.decode(2700000))
  assertEquals(3599999,TransportReturn.target(4000000))
  assertEquals(2700000,TimelineMath.atX(50f,100f,2695000,10000))
  assertTrue(MixAutomation.valid(listOf(MixAutomation.Point(2700000,1f)),0f,2f))
 }
 @Test fun waveformResolutionBounded(){
  assertEquals(128,Waveform.binFrames(48000))
  val size=Waveform.binFrames(Wav.MAX_FRAMES)
  assertEquals(1024,size)
  val n=(Wav.MAX_FRAMES+size-1)/size
  assertTrue(n<=225000)
  val a=ShortArray(n);val b=ShortArray(n);a[n-1]=-100;b[n-1]=200
  val e=Waveform.Envelope(Wav.MAX_FRAMES,a,b,size)
  val bounds=e.bounds(Wav.MAX_FRAMES-1,Wav.MAX_FRAMES)
  assertEquals(-100/32768f,bounds.first,0f);assertEquals(200/32768f,bounds.second,0f)
 }
 @Test fun riffHeaderRepresentsAnHourWithoutOverflow(){
  val f=File.createTempFile("hour122-",".wav")
  try{
   RandomAccessFile(f,"rw").use{out->Wav.header(out,2,Wav.MAX_FRAMES,24);out.seek(40);val size=Integer.reverseBytes(out.readInt());assertEquals(1036800000,size);assertEquals(44L,out.length())}
  }finally{f.delete()}
 }
}
