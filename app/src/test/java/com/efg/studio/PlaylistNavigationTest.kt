package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
class PlaylistNavigationTest{
 @Test fun manualPanDoesNotFollowCursor(){
  val cursor=6800;val span=15000;val duration=120000
  val window=TimelineMath.browseWindow(0,-100f,150f,span,duration)
  assertEquals(10000,window);assertEquals(window,TimelineMath.viewportForCursor(window,cursor,span,duration,false))
  assertEquals(0,TimelineMath.viewportForCursor(window,cursor,span,duration,true))
  assertTrue(TimelineMath.playheadFraction(cursor,window,span)<0f)
 }
 @Test fun browsingClampsToProjectAndNeverChangesTransport(){
  assertEquals(0,TimelineMath.browseWindow(1000,1000f,150f,15000,120000))
  assertEquals(105000,TimelineMath.browseWindow(1000,-10000f,150f,15000,120000))
  assertEquals(0,TimelineMath.browseWindow(0,-100f,100f,30000,30000))
  assertEquals(20000,TimelineMath.atX(100f,150f,10000,15000))
 }
 @Test fun studioTrackMenuExcludesBeatCreationCategories(){
  assertEquals(setOf("Vocal","Beat / Áudio","Pista livre"),TrackIdentity.studioGroups.keys)
  assertEquals(listOf("Beat","Instrumental","Áudio"),TrackIdentity.studioGroups.getValue("Beat / Áudio").map{it.name})
  assertTrue(TrackIdentity.groups.containsKey("Instrumento"))
 }
}
