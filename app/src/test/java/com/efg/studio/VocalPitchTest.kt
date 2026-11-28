package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class VocalPitchTest {
 @Test fun detectsToneAndRejectsSilence(){
  val tone=DoubleArray(400){.4*sin(2*PI*220*it/8000)}
  val f=VocalPitch.estimate(tone)!!
  assertEquals(220.0,f.first,2.0);assertTrue(f.second>.8)
  assertNull(VocalPitch.estimate(DoubleArray(400)))
  assertEquals("A4",VocalPitch.note(69))
 }
}
