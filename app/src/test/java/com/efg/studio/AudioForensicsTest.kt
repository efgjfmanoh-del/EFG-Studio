package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.*
import org.junit.Test
class AudioForensicsTest {
 @Test fun silenceAndImpulseAreMeasuredWithoutChangingFile(){
  val f=File.createTempFile("forensics-",".wav")
  try {
   val data=ByteArray(1024*2)
   PcmSamples.write(data,600*2,32767f,16)
   RandomAccessFile(f,"rw").use{Wav.header(it,1,1024);it.write(data)}
   val before=f.readBytes()
   val report=AudioForensics.analyze(f)
   val c=report.getJSONArray("channels").getJSONObject(0)
   assertEquals(1L,c.getLong("clipped_samples"))
   assertEquals(1L,c.getLong("isolated_impulse_candidates"))
   assertEquals(600,c.getInt("longest_zero_run_frames"))
   assertEquals(1,report.getInt("spectral_windows"))
   assertArrayEquals(before,f.readBytes())
  }finally{f.delete()}
 }
 @Test fun isolatedDeadlineAndLossEscalateSafeBuffer(){
  assertEquals(512,AudioBufferConfig.captureSafeNext(256,0,0,1,1000,12.0,256))
  assertEquals(512,AudioBufferConfig.captureSafeNext(256,0,3,0,1000,1.0,256))
  assertEquals(256,AudioBufferConfig.captureSafeNext(256,0,0,0,1000,2.0,256))
 }
}
