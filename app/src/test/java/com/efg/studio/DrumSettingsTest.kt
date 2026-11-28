package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class DrumSettingsTest{
 @Test fun savedSettingsAndTiming(){
  val s=DrumSettings.initial().copy(swing=.3f,velocity=listOf(40,70,100,127),bars=4)
  assertEquals(s,DrumSettings.decode(s.encode()))
  assertEquals(DrumSettings.initial(),DrumSettings.decode("invalid"))
  assertEquals(6000,DrumPattern.startFrame(1,120,0f))
  assertEquals(7800,DrumPattern.startFrame(1,120,.3f))
  assertEquals(12000,DrumPattern.startFrame(2,120,.3f))
 }
}
