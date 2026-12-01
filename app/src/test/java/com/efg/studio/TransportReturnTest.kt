package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class TransportReturnTest{
 @Test fun pinnedReturnIndependentOfCursor(){
  val p=TransportReturn.toggle(null,16113)
  assertEquals(16113,p)
  assertEquals(16113,TransportReturn.afterStop(p,true,31000))
  assertEquals(31000,TransportReturn.afterStop(p,false,31000))
  assertNull(TransportReturn.toggle(p,31000))
  assertEquals(0,TransportReturn.target(null))
 }
 @Test fun zeroIsValidAndLegacyUnlocked(){
  assertEquals(0,TransportReturn.decode(0))
  assertNull(TransportReturn.decode(-1))
  assertNull(TransportReturn.decode(Wav.MAX_MS))
  assertEquals(Wav.MAX_MS-1,TransportReturn.target(Wav.MAX_MS+300000))
 }
}
