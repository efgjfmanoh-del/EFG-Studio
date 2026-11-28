package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class ProjectLibraryTest {
 @Test fun statusAndGroupsAreIndependent(){
  val a=ProjectLibrary.Entry("a","Voz",stage="Refinar",album="Raízes",playlists=listOf("Rap","Revisar"),updated=1)
  val b=ProjectLibrary.Entry("b","Beat",stage="Finalizada",album="Raízes",playlists=listOf("Rap"),updated=2,favorite=true)
  assertEquals(listOf(b,a),ProjectLibrary.filter(listOf(a,b),album="raízes",playlist="rap"))
  assertEquals(listOf(a),ProjectLibrary.filter(listOf(a,b),stage="Refinar",playlist="Revisar"))
  assertEquals(listOf(b),ProjectLibrary.filter(listOf(a,b),favorites=true))
  assertEquals(listOf(a),ProjectLibrary.filter(listOf(a,b),query="voz"))
 }
 @Test fun legacyDefaultsAndPlaylistDeduplication(){
  val legacy=ProjectLibrary.Entry("legacy","Projeto inicial")
  assertEquals("Nova",legacy.stage);assertEquals(-1,legacy.audioCount)
  assertEquals(listOf("Rap","Revisar"),ProjectLibrary.playlists(" Rap, rap, , Revisar "))
  assertEquals("Nova",ProjectLibrary.stage("desconhecido"))
 }
}
