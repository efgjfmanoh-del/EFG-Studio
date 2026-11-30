package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.Executors
class ProductionToolsTest{
 @Test fun firMeasuresIntersamplePeakAndSilence(){
  val fir=TruePeakFir();repeat(48000){fir.push(.8*sin(2*PI*12000*it/48000+PI/4))}
  val p=fir.finish();assertTrue(p>.72);assertEquals(.8,p,.05)
  assertEquals(0.0,TruePeakFir().finish(),0.0)
 }
 @Test fun automationInterpolatesPersistsAndPreservesLegacy(){
  val points=listOf(MixAutomation.Point(0,0f),MixAutomation.Point(100,1f))
  assertEquals(.5f,MixAutomation.value(points,2400,2f),.00001f)
  assertEquals(1f,MixAutomation.value(points,9999,0f),0f)
  assertEquals(.7f,MixAutomation.value(emptyList(),9999,.7f),0f)
  assertEquals(points,MixAutomation.decode(MixAutomation.encode(points),0f,2f))
  val state=MixRack.State().edit(0){it.copy(gainAutomation=points)}
  MixRack.Engine(256).use{engine->engine.begin(state,256,"","");repeat(256){engine.add(0,it,10000f,10000f)};engine.process(state,256,timelineFrame=2400);assertTrue(engine.meters().all{it.peakL.isFinite()})}
 }
 @Test fun asyncCacheKeepsExactBytesAcrossSequentialAndRandomReads(){
  val f=File.createTempFile("prefetch",".raw");val ex=Executors.newSingleThreadExecutor()
  try{val src=ByteArray(32000){(it*13).toByte()};f.writeBytes(src)
   RandomAccessFile(f,"r").use{file->val c=PcmReadWindow(file,0,src.size.toLong(),4096,ex);val dst=ByteArray(1000)
    for(at in listOf(0,4096,8192,200,27000,30000)){c.read(at.toLong(),dst,dst.size);assertArrayEquals(src.copyOfRange(at,at+dst.size),dst)}
   }
  }finally{ex.shutdownNow();f.delete()}
 }
}
