package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.*
import org.junit.Test

class PureCapture120Test {
 @Test fun floatBoundaryPreservesSubPcm16Signal(){
  val data=floatArrayOf(0.125f,-0.125f,65536f,-65536f)
  LiveOutputPrecision.normalize(data,4)
  assertEquals(0.125f/32768f,data[0],0f)
  assertEquals(-0.125f/32768f,data[1],0f)
  assertEquals(1f,data[2],0f);assertEquals(-1f,data[3],0f)
  LiveOutputPrecision.diagnosticUnits(data,2)
  assertEquals(0.125f,data[0],0f)
  assertEquals(4096,AudioBufferConfig.allocationBytes(512,1000,2,4))
 }
 @Test fun floatClickDoesNotQuantizeUnderlyingSignal(){
  val a=FloatArray(256*2){0.125f};val b=ShortArray(256*2)
  val click=MusicalGrid.Click(120)
  click.mixFloat(a,256,0);click.mix(b,256,0)
  for(i in a.indices)assertEquals(b[i].toFloat()+0.125f,a[i],0.0001f)
 }
 @Test fun verifiesWrittenPcmAndKeepsOriginal(){
  val dir=java.nio.file.Files.createTempDirectory("integrity120").toFile()
  try{
   val f=File(dir,"take.wav");val writer=DryTakeWriter(f,16,4)
   val bytes=byteArrayOf(1,2,3,4,5,6,7,8);writer.offer(bytes,4)
   val result=writer.finish();assertNull(result.error);assertEquals(4,result.frames);assertEquals(true,result.payloadVerified);assertEquals(64,result.payloadSha256!!.length)
   assertArrayEquals(bytes,f.readBytes().copyOfRange(44,52))
  }finally{dir.deleteRecursively()}
 }
 @Test fun generatedFloatMasterReportsHeadroom(){
  val f=File.createTempFile("master120-",".wav")
  try{
   val encoder=RenderEncoder(RenderFormat.FLOAT32,false);val bytes=ByteArray(8)
   RandomAccessFile(f,"rw").use{out->encoder.floatHeader(out,1024);repeat(1024){encoder.write(bytes,0,40000f);encoder.write(bytes,4,0.125f);out.write(bytes)}}
   val report=AudioForensics.analyze(f);assertEquals("IEEE_FLOAT",report.getString("format"));assertEquals(1024,report.getInt("frames"))
   assertEquals(1024L,report.getJSONArray("channels").getJSONObject(0).getLong("clipped_samples"))
   assertEquals(0L,report.getJSONArray("channels").getJSONObject(1).getLong("clipped_samples"))
  }finally{f.delete()}
 }
}
