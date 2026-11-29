package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class AudioIncidentCountersTest{
 @Test fun incrementsAndCoalescing(){
  val c=AudioIncidentCounters()
  assertTrue(c.observe(0,0,0,0,0,0).isEmpty())
  assertEquals(listOf("transport_xrun"),c.observe(1,0,0,10,0,100))
  assertTrue(c.observe(1,2,0,10,0,200).isEmpty())
  assertEquals(listOf("capture_fifo_loss"),c.observe(1,2,0,10,0,1100))
  assertTrue(c.observe(1,2,0,10,0,3000).isEmpty())
 }
 @Test fun unknownCounterAndReset(){
  val c=AudioIncidentCounters()
  assertTrue(c.observe(-1,0,0,0,0,10).isEmpty())
  assertEquals(listOf("transport_xrun"),c.observe(2,0,0,10,0,20))
  assertTrue(c.observe(0,0,0,0,0,2000).isEmpty())
  assertEquals(listOf("transport_xrun","processing_over_budget","input_clipping"),c.observe(1,0,6,40,1,3000))
 }
}
