package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class StudioLayoutTest {
 @Test fun independentTimelineStartsAtCompactPanelAndExpandsOnlyForMix(){
  val compact=StudioLayoutPolicy.trackPanelWidth(false);val expanded=StudioLayoutPolicy.trackPanelWidth(true)
  assertEquals(104f,compact,.001f);assertEquals(144f,expanded,.001f)
  for(header in listOf(compact,expanded))for(cursor in listOf(0,1000,18000,599999,2700000,Wav.MAX_MS-1)){
   val window=TimelineMath.window(cursor,30000)
   assertEquals(cursor,window)
   assertEquals(header,TimelineMath.surfaceAnchorX(360f,header),.001f)
   assertEquals(cursor,TimelineMath.atX(0f,360f-header,window,30000))
   assertTrue(TimelineMath.timeTicks(window,30000).all{it.ms>=cursor})
   assertEquals(cursor,TimelineMath.surfaceAtX(header,360f,header,window,30000))
  }
 }
 @Test fun colorBoundaryIsTheFixedPlayhead(){
  for(width in listOf(320f,360f,393f,1080f)){
   val header=104f;val x=TimelineMath.surfaceAnchorX(width,header)
   assertEquals(header+(width-header)*TimelineMath.ANCHOR,x,.001f)
   assertEquals(17000,TimelineMath.surfaceAtX(x,width,header,TimelineMath.window(17000,30000),30000))
  }
  assertEquals(80f,TimelineMath.surfaceAnchorX(80f,104f),.001f)
 }
 @Test fun fullSurfaceCoordinatesMatchRulerAndLane(){
  val width=360f;val header=104f;val span=30000;val cursor=18000
  val window=TimelineMath.window(cursor,span)
  val x=header+(width-header)*TimelineMath.ANCHOR
  assertEquals(cursor,TimelineMath.surfaceAtX(x,width,header,window,span))
  assertEquals(TimelineMath.atX(50f,width-header,window,span),TimelineMath.surfaceAtX(header+50f,width,header,window,span))
  assertEquals(TimelineMath.atX(0f,width-header,window,span),TimelineMath.surfaceAtX(5f,width,header,window,span))
  assertEquals(TimelineMath.pan(cursor,50f,width-header,span),TimelineMath.surfacePan(cursor,50f,width,header,span))
  assertEquals(0,TimelineMath.surfacePan(0,50f,width,header,span))
  // The former 10-minute boundary is now an ordinary timeline position.
  assertEquals(605858,TimelineMath.surfacePan(599999,-50f,width,header,span))
  // Preserve the upper-bound regression at the new 60-minute limit.
  assertEquals(Wav.MAX_MS-1,TimelineMath.surfacePan(Wav.MAX_MS-1,-50f,width,header,span))
  assertEquals(Wav.MAX_MS-1,TimelineMath.surfaceAtX(width,width,header,Wav.MAX_MS-1000,span))
 }
 @Test fun densityIndependentClipHandlesDoNotStealBlankGestures(){
  assertEquals(-1,TimelineMath.clipDragMode(10f,100f,250f,24f))
  assertEquals(1,TimelineMath.clipDragMode(112f,100f,250f,24f))
  assertEquals(2,TimelineMath.clipDragMode(240f,100f,250f,24f))
  assertEquals(0,TimelineMath.clipDragMode(170f,100f,250f,24f))
  assertEquals(0,TimelineMath.clipDragMode(110f,100f,120f,24f))
  assertEquals(-1,TimelineMath.clipDragMode(95f,100f,120f,24f))
 }
 @Test fun absoluteTimeTicksShareZeroAndStayAlignedWhenPanning(){
  val span=30000
  val window=TimelineMath.window(0,span)
  val ticks=TimelineMath.timeTicks(window,span)
  assertEquals(0,ticks.first().ms)
  assertTrue(ticks.first().major)
  assertTrue(ticks.all{it.ms>=0&&it.ms<=window+span})
  assertEquals(0,TimelineMath.atX((-window).toFloat()/span*500f,500f,window,span))
  val shifted=TimelineMath.timeTicks(1500,span).filter{it.major}.map{it.ms}
  assertTrue(shifted.isNotEmpty())
  assertTrue(shifted.all{it%10000==0})
  assertTrue(TimelineMath.timeTicks(0,0).isEmpty())
 }
 @Test fun trackHeightReservesSpaceForControlsAndLargerText(){
  assertEquals(112f,StudioLayoutPolicy.trackHeight(1f),.001f)
  assertTrue(StudioLayoutPolicy.trackHeight(1.5f)>112f)
  assertEquals(112f,StudioLayoutPolicy.trackHeight(Float.NaN),.001f)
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

 @Test fun rotationAndMixerSizing(){
  assertFalse(StudioLayoutPolicy.wideChrome(393,false));assertTrue(StudioLayoutPolicy.wideChrome(780,true))
  assertTrue(StudioLayoutPolicy.inlineMixer(780,false));assertFalse(StudioLayoutPolicy.inlineMixer(393,true));assertTrue(StudioLayoutPolicy.inlineMixer(1000,false))
  assertTrue(StudioLayoutPolicy.denseMixer(240f));assertEquals(62f,StudioLayoutPolicy.mixerFaderHeight(240f,false),.001f)
  assertEquals(34f,StudioLayoutPolicy.mixerFaderHeight(160f,false),.001f);assertEquals(122f,StudioLayoutPolicy.mixerFaderHeight(500f,false),.001f)
  assertEquals(76f,StudioLayoutPolicy.mixerFaderHeight(500f,true),.001f)
 }
 @Test fun inlineFadersAdaptToAvailableSpace(){assertEquals(28f,StudioLayoutPolicy.inlineFaderHeight(150f),.001f);assertEquals(55f,StudioLayoutPolicy.inlineFaderHeight(200f),.001f);assertEquals(76f,StudioLayoutPolicy.inlineFaderHeight(300f),.001f)}
 @Test fun monitorRequestIsNotActiveWithoutSafeOutput(){
  assertEquals(0,StudioLayoutPolicy.monitorState(false,false));assertEquals(1,StudioLayoutPolicy.monitorState(true,false));assertEquals(2,StudioLayoutPolicy.monitorState(true,true))
 }
 @Test fun movingCursorKeepsViewportUntilBoundary(){
  assertEquals(0,TimelineMath.followWindow(0,1000,10000))
  assertEquals(10000,TimelineMath.followWindow(0,10000,10000))
  assertEquals(.25f,TimelineMath.playheadFraction(12500,10000,10000),.0001f)
 }
}
