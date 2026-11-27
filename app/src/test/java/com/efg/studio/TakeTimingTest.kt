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
}
