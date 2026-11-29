package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class AutomaticAudioPolicyTest{
 @Test fun usbConnectDisconnectAndUnsupported(){
  assertEquals(AudioBackend.OBOE,AudioBackend.automatic(true,true,true,true))
  assertEquals(AudioBackend.STANDARD,AudioBackend.automatic(false,false,true,true))
  assertEquals(AudioBackend.STANDARD,AudioBackend.automatic(false,true,true,true))
  assertEquals(AudioBackend.OBOE,AudioBackend.automatic(false,true,false,true))
  assertEquals(AudioBackend.STANDARD,AudioBackend.automatic(true,true,true,false))
  assertEquals(AudioBackend.STANDARD,AudioBackend.automatic(true,true,true,true,true))
 }
 @Test fun manualAndRepeatedXruns(){
  assertEquals(AudioBackend.STANDARD,AudioBackend.effective(AudioBackend.OBOE,false,false,false,true,true,false))
  assertEquals(AudioBackend.STANDARD,AudioBackend.effective(AudioBackend.STANDARD,false,true,true,true,true,false))
  assertFalse(AudioBackend.unstable(2,0));assertTrue(AudioBackend.unstable(3,0));assertTrue(AudioBackend.unstable(0,1))
 }
}
