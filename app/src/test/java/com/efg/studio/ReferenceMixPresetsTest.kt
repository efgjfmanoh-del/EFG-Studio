package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class ReferenceMixPresetsTest{
 @Test fun referenceChainsPreserveOrderAndBypass(){
  val p=ReferenceMixPresets.entries()
  assertEquals(listOf("vocal chien","ad lib 1","back vocal"),p.map{it.name})
  assertEquals(listOf(Inserts.Kind.DELAY,Inserts.Kind.REVERB,Inserts.Kind.CHORUS,Inserts.Kind.MULTI_EQ,Inserts.Kind.WIDTH,Inserts.Kind.REVERB,Inserts.Kind.MULTI_EQ),p[2].slots.map{it.kind})
  assertTrue(p[2].slots.all{it.enabled})
  assertEquals(5187f,p[2].slots[0].release,0f);assertEquals(4001f,p[2].slots[1].c,0f);assertEquals(1007f,p[2].slots[6].bands[1].hz,0f)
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
 @Test fun gainAndStereoTremoloProcessRealSamples(){
  val back=ReferenceMixPresets.entries()[2].slots
  val l=FloatArray(4800){1000f};val r=l.copyOf()
  val gain=back[4];FxSuite.Processor(gain.kind,gain.model).process(gain,l,r,l.size)
  assertEquals(1000f*10f.pow(1.5f/20f),l[0],.01f);assertArrayEquals(l,r,0f)
  l.fill(1000f);r.fill(1000f);val tr=back[2];FxSuite.Processor(tr.kind,tr.model).process(tr,l,r,l.size)
  assertTrue(l.all{it in 879.99f..1000.01f});assertTrue(r.all{it in 879.99f..1000.01f});assertTrue(l.indices.any{abs(l[it]-r[it])>30f})
 }
 @Test fun bothChainsRunWithFiniteAudio(){
  for(p in ReferenceMixPresets.entries())Inserts.Chain().use{chain->
   val slots=DelaySync.slots(p.slots,120)
   repeat(40){b->val l=FloatArray(256){i->(3000*sin(2*PI*220*(b*256+i)/48000)).toFloat()};val r=l.copyOf();chain.process(slots,l,r,256);assertTrue(l.all{it.isFinite()}&&r.all{it.isFinite()})}
  }
 }
}
