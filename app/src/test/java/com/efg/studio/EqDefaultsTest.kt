package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class EqDefaultsTest{
 @Test fun threeEditableBandsFlatAndGrouped(){
  val b=MultiEq.defaultBands();assertEquals(listOf(MultiEq.Type.LOW_SHELF,MultiEq.Type.BELL,MultiEq.Type.HIGH_SHELF),b.map{it.type})
  assertEquals(0.0,MultiEq.response(b,1000.0),.0001)
  assertTrue(MultiEq.response(listOf(b.first().copy(gain=6f)),30.0)>4.0)
  assertTrue(MultiEq.response(listOf(b.last().copy(gain=6f)),18000.0)>4.0)
  assertEquals("Equalizadores",Inserts.Kind.MULTI_EQ.category)
 }
}
