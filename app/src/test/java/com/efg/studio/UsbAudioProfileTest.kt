package com.efg.studio

import org.junit.Assert.*
import org.junit.Test

class UsbAudioProfileTest {
 private val fast=UsbAudioProfile.Hardware(0x0763,0x2024,"USB Audio",true)
 private val other=UsbAudioProfile.Hardware(0x1234,0x0001,"Other",true)
 @Test fun identifiesExactHardwareNotGenericName(){
  assertTrue(fast.fastTrack)
  assertEquals("0763:2024",fast.id)
  assertEquals("M-Audio Fast Track II",fast.label)
  assertFalse(other.copy(name="Fast Track").fastTrack)
 }
 @Test fun requiresUniqueHardwareAndRoute(){
  assertEquals(UsbAudioProfile.Match.ABSENT,UsbAudioProfile.match(listOf(other),1))
  assertEquals(UsbAudioProfile.Match.WAITING,UsbAudioProfile.match(listOf(fast),0))
  assertEquals(UsbAudioProfile.Match.UNIQUE,UsbAudioProfile.match(listOf(fast,other.copy(audio=false)),1))
  assertEquals(UsbAudioProfile.Match.AMBIGUOUS,UsbAudioProfile.match(listOf(fast,other),1))
  assertEquals(UsbAudioProfile.Match.AMBIGUOUS,UsbAudioProfile.match(listOf(fast,fast),1))
  assertEquals(UsbAudioProfile.Match.AMBIGUOUS,UsbAudioProfile.match(listOf(fast),2))
 }

 @Test fun genericUsbAutoRoute(){assertEquals(UsbAudioProfile.Match.UNIQUE,UsbAudioProfile.automatic(listOf(other),1));assertEquals(UsbAudioProfile.Match.WAITING,UsbAudioProfile.automatic(listOf(other),0));assertEquals(UsbAudioProfile.Match.AMBIGUOUS,UsbAudioProfile.automatic(listOf(other,fast),1));assertEquals(UsbAudioProfile.Match.ABSENT,UsbAudioProfile.automatic(emptyList(),0))}
}
