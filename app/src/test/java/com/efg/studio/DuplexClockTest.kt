package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
class DuplexClockTest{
 @Test fun requiresStableObservationsAcrossTake(){
  val d=TakeTiming.ClockDiagnostics();d.add(100);d.add(120);assertNull(d.estimate())
  d.add(110);assertEquals(110,d.estimate());assertEquals(20,d.spread())
  d.add(700);assertNull(d.estimate());assertEquals(600,d.spread())
 }
 @Test fun rejectsInvalidRange(){
  val d=TakeTiming.ClockDiagnostics();d.add(24001);d.add(-24001);d.add(0);assertNull(d.estimate())
 }
}
