package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class MobileMixPresetsTest{
 @Test fun categoriesAndCompatibility(){
  val all=MixPresetLibrary.factory()
  assertEquals(6,all.size);assertEquals(6,all.map{it.id}.distinct().size)
  assertEquals(listOf(1,2,2,1,0),MixPresetCategory.entries.map{c->all.count{MixPresetLibrary.category(it)==c}})
  assertEquals(MixPresetCategory.MASTER,MixPresetLibrary.initial(0))
  val (clean,loud,beat)=MobileMixPresets.entries()
  assertEquals(listOf(5,6,3),listOf(clean,loud,beat).map{it.slots.size})
  assertNull(MixChainPresets.problem(0,emptyList(),clean,false));assertNotNull(MixChainPresets.problem(1,emptyList(),loud,false))
  assertNotNull(MixChainPresets.problem(0,emptyList(),beat,false));assertNull(MixChainPresets.problem(3,emptyList(),beat,false))
  assertEquals(all,MixChainPresets.decode(MixChainPresets.encode(all)))
  val rack=MixRack.State().edit(3){it.copy(gain=.6f,pan=.1f,sidechain=2)}
  val loaded=MixChainPresets.apply(rack,3,beat,false)
  assertEquals(rack.channel(3).copy(inserts=loaded.channel(3).inserts),loaded.channel(3))
 }
 @Test fun beatEqMakesSpaceWithoutRemovingBass(){
  val bands=MobileMixPresets.entries()[2].slots[0].bands
  assertTrue(MultiEq.response(bands,2500.0)<-1.8)
  assertTrue(abs(MultiEq.response(bands,60.0))<.5)
  assertFalse(bands.first().enabled);assertFalse(bands.last().enabled)
 }
 @Test fun mastersLimitActualChainPeaks(){
  for(p in MobileMixPresets.entries().take(2))Inserts.Chain().use{chain->
   assertEquals(Inserts.Kind.LIMITER,p.slots.last().kind)
   val ceil=32767f*10f.pow(p.slots.last().a/20f)
   repeat(100){block->val l=FloatArray(256){i->(28000*sin(2*PI*90*(block*256+i)/48000)+16000*sin(2*PI*2800*(block*256+i)/48000)).toFloat()};val r=l.copyOf();chain.process(p.slots,l,r,256);assertTrue(l.all{it.isFinite()&&abs(it)<=ceil+.1f});assertTrue(r.all{it.isFinite()&&abs(it)<=ceil+.1f})}
  }
 }
}
