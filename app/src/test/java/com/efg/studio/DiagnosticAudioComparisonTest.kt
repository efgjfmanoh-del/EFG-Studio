package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.ZipFile
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DiagnosticAudioComparisonTest {
 @Test fun retainsOriginalBytesAndProducesSeparateRender(){
  val dir=java.nio.file.Files.createTempDirectory("compare-test").toFile()
  try{
   val raw=File(dir,"take.wav")
   RandomAccessFile(raw,"rw").use{f->Wav.header(f,1,480);repeat(480){f.write(0);f.write(16)}}
   val before=raw.readBytes()
   val out=File(dir,"compare.zip")
   DiagnosticAudioComparison.render(raw,listOf(Wav.Track(raw,0.5f,0f,id="voice")),Wav.Master(),MixRack.State(),JSONObject(),out,dir)
   assertArrayEquals(before,raw.readBytes())
   ZipFile(out).use{z->assertArrayEquals(before,z.getInputStream(z.getEntry("raw-vocal.wav")).use{it.readBytes()});assertTrue(z.getEntry("processed.zip").size>0);assertTrue(z.getEntry("comparison.json").size>0);val forensic=JSONObject(z.getInputStream(z.getEntry("forensics/source-01.json")).bufferedReader().readText());assertEquals(480,forensic.getInt("frames"));assertEquals(64,forensic.getString("sha256").length)}
   val report=File(dir,"report.txt").apply{writeText("test")}
   val bundle=File(dir,"bundle.zip")
   DiagnosticAudioComparison.withReport(out,report,bundle)
   ZipFile(bundle).use{z->assertEquals(2,z.size());assertEquals("test",z.getInputStream(z.getEntry("diagnostics.jsonl")).bufferedReader().readText())}
  }finally{dir.deleteRecursively()}
 }
 @Test fun oldAndNewSourcesRemainUnchangedAndAreMapped(){
  val dir=java.nio.file.Files.createTempDirectory("compare-multi").toFile()
  try{
   fun wav(name:String,value:Int):File=File(dir,name).also{file->RandomAccessFile(file,"rw").use{f->Wav.header(f,1,480);repeat(480){f.write(0);f.write(value)}}}
   val old=wav("take-abcd.wav",12);val next=wav("take-1234.wav",22);val tuned=wav("tune-abcd.wav",14)
   val src=DiagnosticAudioComparison.resolveSource(dir,tuned.name,old.name)!!.copy(clipIds=listOf("old"),trackIds=listOf("voice1"),activeClipIds=listOf("old"))
   val second=DiagnosticAudioComparison.resolveSource(dir,next.name)!!.copy(clipIds=listOf("new"),trackIds=listOf("voice2"),activeClipIds=listOf("new"))
   val before=old.readBytes();val before2=next.readBytes()
   val out=File(dir,"multi.zip")
   DiagnosticAudioComparison.render(listOf(src,second),listOf(Wav.Track(tuned,0.5f,0f,id="old"),Wav.Track(next,0.5f,0f,id="new")),Wav.Master(),MixRack.State(),JSONObject(),out,dir)
   ZipFile(out).use{z->
    assertArrayEquals(before,z.getInputStream(z.getEntry("originals/raw-vocal-01.wav")).use{it.readBytes()})
    assertArrayEquals(before2,z.getInputStream(z.getEntry("originals/raw-vocal-02.wav")).use{it.readBytes()})
    val meta=JSONObject(z.getInputStream(z.getEntry("comparison.json")).bufferedReader().use{it.readText()})
    assertEquals(2,meta.getJSONArray("sources").length())
   }
   assertArrayEquals(before,old.readBytes());assertArrayEquals(before2,next.readBytes())
   assertNull(DiagnosticAudioComparison.resolveSource(dir,"../take-abcd.wav"))
   val imported=wav("audio-1234.wav",10)
   assertEquals("imported_source_raw_unverified",DiagnosticAudioComparison.resolveSource(dir,imported.name)!!.provenance)
  }finally{dir.deleteRecursively()}
 }
}
