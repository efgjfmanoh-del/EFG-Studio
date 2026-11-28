package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*
class MasterMeterTest{
 @Test fun silenceAndGate(){
  assertNull(MasterMeter.integrated(listOf(0.0,1e-12)))
  assertEquals(-20.691,MasterMeter.integrated(listOf(.01,.01,1e-8))!!,.001)
 }
 @Test fun measuresStereoSine(){
  val f=File.createTempFile("master-meter",".wav")
  try{RandomAccessFile(f,"rw").use{w->Wav.header(w,2,48000*3);for(i in 0 until 48000*3){val v=(sin(2*PI*1000*i/48000)*3276.8).roundToInt();repeat(2){w.write(v and 255);w.write((v shr 8) and 255)}}}
   val m=MasterMeter.analyze(f);assertEquals(-20.0,m.samplePeak!!,.05);assertEquals(-20.0,m.integrated!!,.3);assertNotNull(m.shortTerm);assertTrue(m.estimatedPeak!!>=m.samplePeak!!)
  }finally{f.delete()}
 }

 @Test fun measuresPcm24(){
  val f=File.createTempFile("master24",".wav")
  try{RandomAccessFile(f,"rw").use{w->Wav.header(w,1,48000,24);val bytes=ByteArray(3);repeat(48000){n->PcmSamples.write(bytes,0,(3276.8*sin(2*PI*1000*n/48000)).toFloat(),24);w.write(bytes)}}
   val m=MasterMeter.analyze(f);assertEquals(-20.0,m.samplePeak!!,.02);assertNotNull(m.integrated)
  }finally{f.delete()}
 }
}
