package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class BeatIntelligenceTest{
 @Test fun pulseTrainAndSilence(){
  val x=FloatArray(2000){if(it%50==0)1f else 0f}
  assertEquals(120,BeatIntelligence.tempo(x).first)
  assertNull(BeatIntelligence.tempo(FloatArray(2000)).first)
 }
 @Test fun tonalProfileAndAmbiguity(){
  assertEquals("C maior",BeatIntelligence.key(doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88)).first)
  assertNull(BeatIntelligence.key(DoubleArray(12){1.0}).first)
 }
}
