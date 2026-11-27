package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class BrandTimelineTest {
 @Test fun brandPresetsMatchSolarizedSpec(){
  assertEquals(listOf("esmeralda","fenix","girassol"),BrandThemes.all.map{it.id})
  assertEquals(listOf(0xFF33D69BL,0xFFF06A70L,0xFFE9B62FL),BrandThemes.all.map{it.primary})
  assertEquals(listOf(0xFF4FD8A7L,0xFFFF777BL,0xFFFFD66BL),BrandThemes.all.map{it.light})
  assertEquals(listOf(0xFF0B3023L,0xFF300B0EL,0xFF30270BL),BrandThemes.all.map{it.bg})
  assertEquals(listOf(0xFF104332L,0xFF431014L,0xFF433810L),BrandThemes.all.map{it.card})
  assertTrue(BrandThemes.all.all{it.swatches.first()==it.bg&&it.swatches[1]==it.card&&it.swatches.size==7})
 }
 @Test fun fixedGlobalCursorAndNonDestructiveSplit(){
  val w=TimelineMath.window(24000,10000);assertEquals(24000,TimelineMath.atX(38f,100f,w,10000))
  assertEquals(23000,TimelineMath.pan(24000,10f,100f,10000))
  assertEquals(0,TimelineMath.pan(1,100f,100f,10000))
  assertNull(TimelineMath.split(4800,48000,100,200,4800))
  val p=TimelineMath.split(4800,48000,100,200,14800)!!
  assertEquals(10000,48000-100-p.firstTrimOut)
  assertEquals(14800,p.secondStart);assertEquals(10100,p.secondTrimIn)
 }
}
