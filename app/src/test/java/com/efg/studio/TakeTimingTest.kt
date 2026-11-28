package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class TakeTimingTest {
 @Test fun manualPlacementPreservesBoundaries(){
  assertEquals(48000-4800,TakeTiming.correctedStart(48000,24000,100))
  assertEquals(48000+4800,TakeTiming.correctedStart(48000,24000,-100))
  assertEquals(0,TakeTiming.correctedStart(0,1000,100))
  assertEquals(Wav.MAX_FRAMES-1000,TakeTiming.correctedStart(Wav.MAX_FRAMES-1000,1000,-100))
 }

 @Test fun clockAlignmentAndZeroBoundary(){
  val offset=TakeTiming.timestampOffset(4800,1_100_000_000L,2400,1_100_000_000L,0)
  assertEquals(-2400,offset!!)
  assertEquals(-2400,TakeTiming.stableOffset(listOf(-2410,-2400,-2390))!!)
  assertNull(TakeTiming.stableOffset(listOf(-2000,0,2000)))
  assertEquals(TakeTiming.Placement(0,2400),TakeTiming.placement(0,48000,0,offset))
  assertEquals(TakeTiming.Placement(43200,0),TakeTiming.placement(48000,48000,100,offset))
 }

 @Test fun manualAtZeroUsesNonDestructiveTrim(){assertEquals(TakeTiming.Placement(0,4800),TakeTiming.placement(0,48000,100,null));assertEquals(TakeTiming.Placement(0,0),TakeTiming.placement(0,1000,100,null));assertEquals(TakeTiming.Placement(0,2400),TakeTiming.placement(2400,48000,100,null))}
 @Test fun fixedCalibrationHonorsManualZeroAndPreservesProfile(){assertTrue(TakeTiming.fixedCalibration(0,0,false));assertTrue(TakeTiming.fixedCalibration(35,35,false));assertFalse(TakeTiming.fixedCalibration(35,0,false));assertFalse(TakeTiming.fixedCalibration(0,0,true));assertFalse(TakeTiming.fixedCalibration(35,35,true));assertFalse(TakeTiming.fixedCalibration(null,0,false));assertTrue(AudioBufferConfig.adaptiveAllowed(true,0,true,0,TakeTiming.fixedCalibration(35,0,true)))}
}
