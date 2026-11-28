package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class MusicalGridTest{
 @Test fun snapAndTicks(){
  assertEquals(24000,MusicalGrid.snapFrame(25000,120,MusicalGrid.Snap.BEAT))
  assertEquals(6000,MusicalGrid.snapFrame(5100,120,MusicalGrid.Snap.SIXTEENTH))
  assertEquals(25000,MusicalGrid.snapFrame(25000,120,MusicalGrid.Snap.OFF))
  assertEquals(96000,MusicalGrid.snapFrame(95000,120,MusicalGrid.Snap.BAR))
  val ticks=MusicalGrid.ticks(-100,2200,120)
  assertEquals(listOf(0L,1L,2L,3L,4L),ticks.map{it.beat})
  assertTrue(ticks.first().bar);assertTrue(ticks.last().bar)
 }
 @Test fun clicksAreSamplePositionedAcrossBlocks(){
  val click=MusicalGrid.Click(120)
  val one=ShortArray(48000*2);click.mix(one,48000,0)
  val part=ShortArray(256*2);click.mix(part,256,23900)
  assertArrayEquals(one.copyOfRange(23900*2,(23900+256)*2),part)
  assertTrue(one.take(1440).any{it.toInt()!=0});assertEquals(0,one[10000].toInt())
 }
}
