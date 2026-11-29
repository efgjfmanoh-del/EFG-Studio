package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
class LiveTuneTargetTest {
 private fun p(midi:Double,frame:Long,confidence:Double=.95)=LivePitchTracker.Reading(220.0,confidence,midi,0.0,frame,.02)
 @Test fun boundaryAndVotes(){
  val t=LiveTuneTarget();val s=TuneCorrection.Settings()
  assertEquals(60,t.update(p(60.1,1200),s))
  assertEquals(60,t.update(p(60.55,2400),s))
  assertEquals(60,t.update(p(60.8,3600),s))
  repeat(15){assertEquals(60,t.update(p(60.8,3600),s))}
  assertEquals(61,t.update(p(60.8,4800),s))
  assertEquals(61,t.update(p(60.48,6000),s))
  assertNull(t.update(null,s));assertEquals(60,t.update(p(60.1,7200),s))
  assertNull(t.update(p(60.1,8400,.5),s))
 }
 @Test fun immediateJumpFastAndScaleChange(){
  val t=LiveTuneTarget();val s=TuneCorrection.Settings()
  assertEquals(60,t.update(p(60.1,1200),s));assertEquals(65,t.update(p(65.1,2400),s))
  assertEquals(66,t.update(p(65.6,3600),s.copy(speedMs=5f)))
  assertEquals(65,t.update(p(65.4,4800),s.copy(speedMs=5f)))
  val major=s.copy(scale=TuneCorrection.Scale.MAJOR,root=0)
  assertEquals(67,t.update(p(66.8,4800),major))
 }
}
