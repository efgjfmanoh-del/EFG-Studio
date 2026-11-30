package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class ReferenceMixPresetsTest{
 @Test fun referenceChainsPreserveOrderAndBypass(){
  val p=ReferenceMixPresets.entries()
  assertEquals(listOf("vocal chien","ad lib 1"),p.map{it.name})
  assertEquals(listOf(Inserts.Kind.MULTI_EQ,Inserts.Kind.COMP,Inserts.Kind.PARAMETRIC,Inserts.Kind.GATE,Inserts.Kind.CHORUS,Inserts.Kind.DEESSER,Inserts.Kind.OPTO,Inserts.Kind.REVERB,Inserts.Kind.DELAY),p[0].slots.map{it.kind})
  assertEquals(listOf(true,true,true,true,true,true,true,false,false),p[0].slots.map{it.enabled})
  assertEquals(listOf(Inserts.Kind.GATE,Inserts.Kind.MULTI_EQ,Inserts.Kind.OPTO,Inserts.Kind.CHORUS,Inserts.Kind.DELAY,Inserts.Kind.REVERB),p[1].slots.map{it.kind})
  assertTrue(p[1].slots.all{it.enabled})
  assertEquals(p,MixChainPresets.decode(MixChainPresets.encode(p)))
  val state=MixRack.State().edit(2){it.copy(gain=.4f,pan=.2f)}
  val applied=MixChainPresets.apply(state,2,p[0],false)
  assertEquals(.4f,applied.channel(2).gain,0f);assertEquals(.2f,applied.channel(2).pan,0f)
  assertEquals(9,applied.channel(2).inserts.size);assertNotEquals(p[0].slots[0].id,applied.channel(2).inserts[0].id)
 }
 @Test fun filteredDelayHasIndependentDryAndAudibleFilteredEcho(){
  val slot=ReferenceMixPresets.entries()[1].slots[4].copy(a=10f,b=0f,c=0f,extra=0f,extra2=0f)
  val l=FloatArray(2048);l[0]=10000f;val r=l.copyOf()
  FxSuite.Processor(Inserts.Kind.DELAY,slot.model).process(slot,l,r,l.size)
  assertEquals(10000f,l[0],.001f);assertTrue(l[480]>1000f);assertTrue(l.all{it.isFinite()});assertArrayEquals(l,r,0f)
 }
 @Test fun bothChainsRunWithFiniteAudio(){
  for(p in ReferenceMixPresets.entries())Inserts.Chain().use{chain->
   val slots=DelaySync.slots(p.slots,120)
   repeat(40){b->val l=FloatArray(256){i->(3000*sin(2*PI*220*(b*256+i)/48000)).toFloat()};val r=l.copyOf();chain.process(slots,l,r,256);assertTrue(l.all{it.isFinite()}&&r.all{it.isFinite()})}
  }
 }
}
