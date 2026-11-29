package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
class ProjectRevisionsTest{
 @Test fun savesAreDistinctAndTyped(){
  val dir=Files.createTempDirectory("revision").toFile()
  try{
   val first=ProjectRevisions.write(dir,"project1","Caravela",mapOf("project.project1.bpm" to 90,"project.project1.masterGain" to -2f,"project.project1.lanes" to "[]","theme" to 4),1000)
   val second=ProjectRevisions.write(dir,"project1","Caravela",mapOf("project.project1.bpm" to 120,"project.project1.lanes" to "[]"),2000)
   assertEquals(listOf(second.file,first.file),ProjectRevisions.list(dir,"project1").map{it.file})
   val old=ProjectRevisions.read(dir,"project1",first.file);assertEquals(90,old["bpm"]);assertEquals(-2f,old["masterGain"]);assertFalse(old.containsKey("theme"))
  }finally{dir.deleteRecursively()}
 }
 @Test fun legacyInstrumentAudioAndPatternMetadataRemainReadable(){
  val dir=Files.createTempDirectory("legacy-instrument").toFile()
  try{
   val files=listOf("drums-legacy.wav","notes-legacy.wav")
   for(name in files)java.io.RandomAccessFile(java.io.File(dir,name),"rw").use{f->Wav.header(f,1,16);f.write(ByteArray(32))}
   val before=files.map{java.io.File(dir,it).readBytes()}
   val lanes=org.json.JSONArray().apply{for(name in files)put(org.json.JSONObject().put("file",name).put("frames",16))}.toString()
   val snapshot=ProjectRevisions.write(dir,"legacy","Old beat",mapOf("lanes" to lanes,"drumPattern" to "old-opaque-drums","notePattern" to "old-opaque-notes"),1000)
   val values=ProjectRevisions.read(dir,"legacy",snapshot.file)
   assertEquals(lanes,values["lanes"]);assertEquals("old-opaque-drums",values["drumPattern"]);assertEquals("old-opaque-notes",values["notePattern"])
   files.forEachIndexed{i,name->assertArrayEquals(before[i],java.io.File(dir,name).readBytes())}
  }finally{dir.deleteRecursively()}
 }
}
