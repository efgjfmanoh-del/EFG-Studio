package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class DelaySyncTest {
 @Test fun divisionsAndLegacy(){
  val s=Inserts.newSlot("x",Inserts.Kind.DELAY).copy(extra2=2f)
  assertEquals(250f,DelaySync.resolve(s,120).a,.001f)
  assertEquals(500f,DelaySync.resolve(s,60).a,.001f)
  assertEquals(2000f,DelaySync.resolve(s.copy(extra2=6f),20).a,.001f)
  assertEquals(s.copy(extra2=0f),DelaySync.resolve(s.copy(extra2=0f),60))
  val rack=MixRack.State().edit(1){it.copy(inserts=listOf(s))}
  assertEquals(500f,DelaySync.rack(rack,60).channel(1).inserts.first().a,.001f)
  assertEquals(250f,rack.channel(1).inserts.first().a,.001f)
 }
}
