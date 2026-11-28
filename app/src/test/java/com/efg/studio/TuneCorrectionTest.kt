package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
import java.io.File
import java.io.RandomAccessFile
class TuneCorrectionTest {
 @Test fun scaleAndImportedKey(){
  val s=TuneCorrection.fromKey("E♭ menor")
  assertEquals(3,s.root);assertEquals(TuneCorrection.Scale.MINOR,s.scale)
  assertEquals(69,TuneCorrection.targetMidi(69.4,TuneCorrection.Settings(9,TuneCorrection.Scale.MAJOR)))
 }
 @Test fun realPitchCorrectionPreservesLengthAndSilence(){
  val input=FloatArray(48000){i->(10000*sin(2*PI*450*i/48000)).toFloat()}
  val (out,result)=TuneCorrection.correct(input,TuneCorrection.Settings(9,TuneCorrection.Scale.MAJOR,1f,5f))
  assertEquals(input.size,out.size);assertTrue(result.changedRegions>0);assertTrue(out.all{it.isFinite()})
  val dec=DoubleArray(400){i->out[18000+i*6]/32768.0}
  val hz=VocalPitch.estimate(dec)!!.first
  assertTrue("corrected F0 "+hz,abs(hz-440)<6)
  val silence=FloatArray(4800)
  assertArrayEquals(silence,TuneCorrection.correct(silence,TuneCorrection.Settings()).first,0f)
  assertArrayEquals(input,TuneCorrection.correct(input,TuneCorrection.Settings(amount=0f)).first,0f)
 }
 @Test fun renderPreservesSourceTrimAnd24Bit(){
  val source=File.createTempFile("original",".wav");val dest=File(source.parentFile,"corrected-"+java.util.UUID.randomUUID()+".wav")
  try{
   val raw=ByteArray(48000*3);for(i in 0 until 48000)PcmSamples.write(raw,i*3,(12000*sin(2*PI*450*i/48000)).toFloat(),24)
   RandomAccessFile(source,"rw").use{Wav.header(it,1,48000,24);it.write(raw);PcmSamples.pad(it,48000,3)}
   val bytes=source.readBytes();TuneCorrection.render(source,dest,2400,2400,TuneCorrection.Settings(9,TuneCorrection.Scale.MAJOR,1f,5f))
   assertArrayEquals(bytes,source.readBytes());assertEquals(Wav.info(source),Wav.info(dest));assertArrayEquals(bytes.copyOfRange(0,44+7200),dest.readBytes().copyOfRange(0,44+7200))
  }finally{source.delete();dest.delete()}
 }
}
