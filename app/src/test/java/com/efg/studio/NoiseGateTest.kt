package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class NoiseGateTest {
 private fun run(p:FxSuite.Processor,s:Inserts.Slot,amplitude:Float,frames:Int=4800):Float{
  val l=FloatArray(frames){amplitude};val r=l.copyOf();p.process(s,l,r,frames);assertEquals(l.last(),r.last(),.001f);return l.last()
 }
 @Test fun hysteresisKeepsOpenAndClosesBelowLowerThreshold(){
  val p=FxSuite.Processor(Inserts.Kind.GATE);val s=Inserts.newSlot("g",Inserts.Kind.GATE).copy(a=-40f,b=40f,c=0f,attack=.1f,release=10f,extra=6f)
  assertEquals(1000f,run(p,s,1000f),1f)
  assertEquals(250f,run(p,s,250f),1f)
  assertTrue(run(p,s,100f)<2f)
  assertTrue(run(p,s,250f)<4f)
  assertEquals(1000f,run(p,s,1000f),1f)
 }
 @Test fun dryMixAndActualReduction(){
  val p=FxSuite.Processor(Inserts.Kind.GATE);val s=Inserts.newSlot("g",Inserts.Kind.GATE).copy(a=-30f,b=60f,c=0f,release=10f,mix=0f)
  assertEquals(50f,run(p,s,50f),.001f);assertEquals(0f,p.reduction,.001f)
  assertEquals(25f,run(p,s.copy(mix=.5f),50f),.1f);assertEquals(6f,p.reduction,.1f)
 }
 @Test fun holdPreservesShortPause(){
  val p=FxSuite.Processor(Inserts.Kind.GATE);val s=Inserts.newSlot("g",Inserts.Kind.GATE).copy(a=-40f,b=40f,c=100f,attack=.1f,release=10f)
  run(p,s,1000f);assertEquals(30f,run(p,s,30f,2400),.1f);assertTrue(run(p,s,30f,9600)<1f)
 }
 @Test fun safeDefaultAndPresetsPreserveIdentity(){
  val s=Inserts.newSlot("abc",Inserts.Kind.GATE)
  assertEquals(18f,s.b,.001f);assertEquals(5f,s.extra,.001f)
 }
}
