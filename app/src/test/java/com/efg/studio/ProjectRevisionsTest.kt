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
}
