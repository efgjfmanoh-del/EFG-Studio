package com.efg.studio

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import org.junit.Test
import org.junit.Assert.*

class ProfessionalIntegrationTest{
 @Test fun writerPreservesOrderAnd24BitSamples(){
  val dir=kotlin.io.path.createTempDirectory().toFile()
  try{
   val file=File(dir,"take-"+UUID.randomUUID()+".wav")
   val writer=DryTakeWriter(file,24,4)
   val b=ByteArray(12){it.toByte()}
   writer.offer(b,4);b.fill(77);writer.offer(b,3)
   val result=writer.finish();assertNull(result.error);assertEquals(7,result.frames)
   val info=Wav.info(file);assertEquals(24,info.bits);assertEquals(7,info.frames)
   assertArrayEquals(ByteArray(12){it.toByte()}+ByteArray(9){77},file.readBytes().copyOfRange(44,65))
   assertTrue(TakeRecovery.list(dir).isEmpty())
  }finally{dir.deleteRecursively()}
 }
 @Test fun interruptedFileIsRecoveredWithoutMutation(){
  val dir=kotlin.io.path.createTempDirectory().toFile()
  try{
   val part=File(dir,"take-"+UUID.randomUUID()+".wav.part")
   RandomAccessFile(part,"rw").use{Wav.header(it,1,0,24);it.write(byteArrayOf(1,2,3,4,5,6,7))}
   val before=part.readBytes();val entry=TakeRecovery.list(dir).single();assertEquals(2,entry.frames)
   val out=ByteArrayOutputStream();TakeRecovery.export(dir,part,File(dir,"tmp.wav"),out)
   val restored=File(dir,"restored.wav");restored.writeBytes(out.toByteArray())
   assertEquals(2,Wav.info(restored).frames);assertArrayEquals(before,part.readBytes())
   assertArrayEquals(byteArrayOf(1,2,3,4,5,6),restored.readBytes().copyOfRange(44,50))
  }finally{dir.deleteRecursively()}
 }
 @Test fun waveformHierarchyMatchesDirectExtrema(){
  val random=kotlin.random.Random(5);val l=ShortArray(101){random.nextInt(-32768,0).toShort()};val h=ShortArray(101){random.nextInt(0,32768).toShort()}
  val e=Waveform.Envelope(101*128,l,h)
  for(a in l.indices)for(b in a..l.lastIndex){
   val x=e.bounds(a*128,(b+1)*128)
   assertEquals(l.sliceArray(a..b).minOrNull()!!/32768f,x.first,0f)
   assertEquals(h.sliceArray(a..b).maxOrNull()!!/32768f,x.second,0f)
  }
 }
 @Test fun preservesFractionalTempoAndAlternatives(){
  val result=BeatIntelligence.Result(143,.8f,"A menor",.2f,143.25)
  val v=BeatImportPolicy.resolve(120,120.0,"Não definida",result)
  assertEquals(143.25,v.exactBpm,0.0);assertEquals(listOf(71.625,286.5),result.alternatives)
  assertNull(BeatIntelligence.tempoExact(FloatArray(2000)).first)
 }
}
