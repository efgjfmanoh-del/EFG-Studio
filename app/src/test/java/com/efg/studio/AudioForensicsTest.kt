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
 @Test fun pcm24GridEvidenceDoesNotAlterSource(){
  fun measure(values:FloatArray):org.json.JSONObject{
   val file=File.createTempFile("grid-",".wav")
   try{
    val data=ByteArray(values.size*3)
    values.forEachIndexed{i,v->PcmSamples.write(data,i*3,v,24)}
    RandomAccessFile(file,"rw").use{Wav.header(it,1,values.size,24);it.write(data);PcmSamples.pad(it,values.size,3)}
    val before=file.readBytes()
    return AudioForensics.analyze(file).getJSONArray("channels").getJSONObject(0).also{assertArrayEquals(before,file.readBytes())}
   }finally{file.delete()}
  }
  val aligned=measure(floatArrayOf(0f,100f,-100f,42f))
  assertTrue(aligned.getBoolean("pcm24_consistent_with_pcm16_grid"))
  assertEquals(3L,aligned.getLong("pcm24_nonzero_samples"))
  assertEquals(0L,aligned.getLong("pcm24_off_pcm16_grid_samples"))
  val fine=measure(floatArrayOf(0f,100.25f,-100f,42f))
  assertFalse(fine.getBoolean("pcm24_consistent_with_pcm16_grid"))
  assertEquals(1L,fine.getLong("pcm24_off_pcm16_grid_samples"))
  assertTrue(measure(floatArrayOf(0f,0f,0f,0f)).isNull("pcm24_consistent_with_pcm16_grid"))
 }
 @Test fun gainGuidanceDoesNotChangeInput(){
  assertEquals(CaptureQuality.GainStatus.NO_SIGNAL,CaptureQuality.gainStatus(0f))
  assertEquals(CaptureQuality.GainStatus.LOW,CaptureQuality.gainStatus(0.0213f))
  assertEquals(CaptureQuality.GainStatus.HEADROOM,CaptureQuality.gainStatus(0.42f))
  assertEquals(CaptureQuality.GainStatus.HOT,CaptureQuality.gainStatus(0.75f))
  assertEquals(CaptureQuality.GainStatus.CLIPPED,CaptureQuality.gainStatus(0.5f,1))
 }
 @Test fun isolatedDeadlineAndLossEscalateSafeBuffer(){
  assertEquals(512,AudioBufferConfig.captureSafeNext(256,0,0,1,1000,12.0,256))
  assertEquals(512,AudioBufferConfig.captureSafeNext(256,0,3,0,1000,1.0,256))
  assertEquals(256,AudioBufferConfig.captureSafeNext(256,0,0,0,1000,2.0,256))
 }
}
