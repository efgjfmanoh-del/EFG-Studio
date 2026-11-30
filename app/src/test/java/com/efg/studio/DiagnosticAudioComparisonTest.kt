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
   ZipFile(out).use{z->assertArrayEquals(before,z.getInputStream(z.getEntry("raw-vocal.wav")).use{it.readBytes()});assertTrue(z.getEntry("processed.zip").size>0);assertTrue(z.getEntry("comparison.json").size>0)}
   val report=File(dir,"report.txt").apply{writeText("test")}
   val bundle=File(dir,"bundle.zip")
   DiagnosticAudioComparison.withReport(out,report,bundle)
   ZipFile(bundle).use{z->assertEquals(2,z.size());assertEquals("test",z.getInputStream(z.getEntry("diagnostics.jsonl")).bufferedReader().readText())}
  }finally{dir.deleteRecursively()}
 }
}
