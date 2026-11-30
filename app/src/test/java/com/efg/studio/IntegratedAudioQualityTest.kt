package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*
class IntegratedAudioQualityTest{
 @Test fun rampReachesExactGoalAndDoesNotRestart(){
  val r=ParameterRamp(240);r.target(0f);assertEquals(0f,r.next(),0f);r.target(1f)
  repeat(120){assertTrue(r.next() in 0f..1f)}
  assertEquals(.5f,r.value,.00001f);r.target(1f);repeat(120){r.next()}
  assertEquals(1f,r.value,0f);r.target(0f);assertTrue(r.next()>.99f)
 }
 @Test fun insertBlendTransitionsWithoutBlockStep(){
  val chain=Inserts.Chain();val slot=Inserts.newSlot("w",Inserts.Kind.WIDTH).copy(a=0f,blend=0f)
  val l=FloatArray(256){10000f};val r=FloatArray(256){-10000f}
  chain.process(listOf(slot),l,r,256);assertEquals(10000f,l.last(),0f)
  l.fill(10000f);r.fill(-10000f);chain.process(listOf(slot.copy(blend=1f)),l,r,256)
  assertTrue(l.first()>9900f);assertEquals(0f,l.last(),0f)
  assertTrue((1 until l.size).all{abs(l[it]-l[it-1])<50f});chain.close()
 }
 @Test fun cacheBudgetAndTelemetry(){
  assertEquals(65536,PcmReadWindow.capacityFor(1));assertEquals(32768,PcmReadWindow.capacityFor(32))
  val f=File.createTempFile("pcm-window",".raw")
  try{val bytes=ByteArray(12000){it.toByte()};f.writeBytes(bytes)
   RandomAccessFile(f,"r").use{file->val cache=PcmReadWindow(file,0,bytes.size.toLong(),4096);val dst=ByteArray(128)
    cache.read(100,dst,128);assertArrayEquals(bytes.copyOfRange(100,228),dst)
    cache.read(200,dst,128);assertEquals(1L,cache.fills);assertEquals(4096L,cache.diskBytes)
    cache.read(9000,dst,128);assertEquals(2L,cache.fills);assertEquals(384L,cache.requestedBytes);assertTrue(cache.readNs>=cache.maxReadNs)
   }
  }finally{f.delete()}
 }
}
