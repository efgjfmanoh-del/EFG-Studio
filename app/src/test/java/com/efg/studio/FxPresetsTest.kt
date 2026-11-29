package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
class FxPresetsTest {
 @Test fun factoryCoversKindsAndCategories(){
  val categories=Inserts.Kind.entries.map{it.category}.toSet()
  val modeled=Inserts.Kind.entries.filter{FxPresets.models(it).isNotEmpty()}.map{it.category}.toSet()
  assertEquals(categories-"Afinação vocal",modeled)
  for(k in Inserts.Kind.entries){
   assertTrue(FxPresets.factory(k).size>=3)
   for(p in FxPresets.factory(k)){
    val current=Inserts.newSlot("keep",k).copy(enabled=false)
    val applied=FxPresets.apply(current,p.slot)
    assertEquals("keep",applied.id);assertFalse(applied.enabled)
    val l=FloatArray(256){if(it==0)16000f else 0f};val r=l.copyOf()
    Inserts.Chain().use{it.process(listOf(applied.copy(enabled=true)),l,r,256)}
    assertTrue(l.all{it.isFinite()}&&r.all{it.isFinite()})
   }
  }
 }
}
