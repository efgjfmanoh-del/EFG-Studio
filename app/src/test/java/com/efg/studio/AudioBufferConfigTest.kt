package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class AudioBufferConfigTest {
 @Test fun profilesPreserveLegacyAndHonorHardwareMinimum(){
  assertEquals(256,AudioBufferConfig.block(0))
  assertEquals(4096,AudioBufferConfig.allocationBytes(0,1000,2))
  assertEquals(2048,AudioBufferConfig.allocationBytes(0,1000,1))
  assertEquals(128,AudioBufferConfig.block(128))
  assertEquals(512,AudioBufferConfig.allocationBytes(128,128,2))
  assertEquals(4096,AudioBufferConfig.allocationBytes(128,4096,2))
  assertEquals(8192,AudioBufferConfig.allocationBytes(2048,1000,2))
  assertEquals(0,AudioBufferConfig.normalize(-1))
  assertEquals(0,AudioBufferConfig.normalize(123))
 }
 @Test fun durationIsNotRoundTripLatency(){
  assertEquals(2.6666667,AudioBufferConfig.milliseconds(128),.00001)
  assertEquals(10.6666667,AudioBufferConfig.milliseconds(512),.00001)
  assertEquals(21.3333333,AudioBufferConfig.milliseconds(1024),.00001)
 }

 @Test fun adaptiveRespectsCalibrationAndRespondsToLoad(){assertTrue(AudioBufferConfig.adaptiveAllowed(true,0,true,0));assertFalse(AudioBufferConfig.adaptiveAllowed(true,0,true,0,true));assertFalse(AudioBufferConfig.adaptiveAllowed(true,0,true,20));assertFalse(AudioBufferConfig.adaptiveAllowed(true,128,true,0));assertEquals(512,AudioBufferConfig.adaptiveNext(256,0,6,100));assertEquals(256,AudioBufferConfig.adaptiveNext(256,0,5,100));assertEquals(512,AudioBufferConfig.adaptiveNext(256,1,0,0))}
}
