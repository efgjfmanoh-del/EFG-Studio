package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class AudioBackendTest {
 @Test fun oldProjectsDefaultToStandard(){
  assertEquals(AudioBackend.STANDARD,AudioBackend.parse(""))
  assertEquals(AudioBackend.STANDARD,AudioBackend.parse("unknown"))
  assertEquals(AudioBackend.OBOE,AudioBackend.parse("OBOE"))
 }
 @Test fun usbRouteGate(){
  assertTrue(AudioBackend.routeAllowed(true,true,false,false))
  assertTrue(AudioBackend.routeAllowed(true,true,true,true))
  assertFalse(AudioBackend.routeAllowed(false,true,true,true))
  assertFalse(AudioBackend.routeAllowed(true,true,true,false))
  assertFalse(AudioBackend.routeAllowed(true,false,false,false))
 }
}
