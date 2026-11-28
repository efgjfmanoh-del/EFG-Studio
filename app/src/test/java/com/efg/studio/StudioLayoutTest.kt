package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class StudioLayoutTest {
 @Test fun trackHeightReservesSpaceForControlsAndLargerText(){
  assertEquals(88f,StudioLayoutPolicy.trackHeight(1f),.001f)
  assertTrue(StudioLayoutPolicy.trackHeight(1.5f)>88f)
  assertEquals(88f,StudioLayoutPolicy.trackHeight(Float.NaN),.001f)
 }
 @Test fun onlyUnsavedLegacyAudioGetsMigrated(){
  assertTrue(StudioLayoutPolicy.restoreLegacyAudio(true,false,true))
  assertFalse(StudioLayoutPolicy.restoreLegacyAudio(false,false,true))
  assertFalse(StudioLayoutPolicy.restoreLegacyAudio(true,true,true))
  assertFalse(StudioLayoutPolicy.restoreLegacyAudio(true,false,false))
 }
 @Test fun pinchIsBoundedAndReversible(){
  assertEquals(2f,TimelineMath.pinchZoom(1f,2f),.0001f)
  assertEquals(1f,TimelineMath.pinchZoom(2f,.5f),.0001f)
  assertEquals(12f,TimelineMath.pinchZoom(10f,2f),.0001f)
  assertEquals(1f,TimelineMath.pinchZoom(2f,.1f),.0001f)
  assertEquals(3f,TimelineMath.pinchZoom(3f,Float.NaN),.0001f)
  assertEquals(3f,TimelineMath.pinchZoom(3f,0f),.0001f)
 }
 @Test fun keyLabelsReflectStoredMetadata(){
  assertEquals("Gm",TimelineMath.keyLabel("G menor"))
  assertEquals("C♯",TimelineMath.keyLabel("C♯ maior"))
  assertEquals("—",TimelineMath.keyLabel("Não definida"))
 }
}
