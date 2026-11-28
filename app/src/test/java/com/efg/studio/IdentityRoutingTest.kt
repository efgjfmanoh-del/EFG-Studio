package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class IdentityRoutingTest{
 @Test fun inheritsOnlyUnusedChannel(){
  val s=MixRack.State().assignIdentity("ad",2,"Ad-libs",0xFFB49DF8L)
  assertEquals("Ad-libs",s.channel(2).name);assertEquals(0xFFB49DF8L,s.channel(2).color)
  val t=s.assignIdentity("lead",2,"Lead",1L);assertEquals("Ad-libs",t.channel(2).name)
  assertEquals("Master",t.assignIdentity("lead",0,"Lead",1L).channel(0).name)
  val custom=MixRack.State().edit(3){it.copy(name="Bus")}
  assertEquals("Bus",custom.assignIdentity("a",3,"Vocal",1L).channel(3).name)
 }
 @Test fun routeAndDetectorAreIndependent(){
  val s=MixRack.State().connect(2,3,false).connect(2,4,true)
  assertEquals(1f,s.channel(2).sends[3]!!,.001f);assertFalse(s.channel(2).sends.containsKey(4));assertEquals(2,s.channel(4).sidechain)
  try{s.connect(3,2,false);fail("cycle")}catch(_:IllegalArgumentException){}
 }
}
