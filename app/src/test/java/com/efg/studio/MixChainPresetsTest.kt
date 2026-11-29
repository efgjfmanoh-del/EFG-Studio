package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class MixChainPresetsTest {
 private fun slot(kind:Inserts.Kind,id:String)=Inserts.newSlot(id,kind)
 @Test fun roundTripAllSettingsAndOrder(){
  val bands=MultiEq.defaultBands().map{it.copy(dynamic=true,threshold=-31f,range=4.5f)}
  val a=listOf(slot(Inserts.Kind.MULTI_EQ,"eq").copy(bands=bands,blend=.8f),slot(Inserts.Kind.OPTO,"op").copy(a=63f,b=3f,mix=.65f,enabled=false),slot(Inserts.Kind.MULTIBAND,"mb").copy(compressionBands=List(3){i->Inserts.BandDynamics(-20f-i,2f+i,1f,6f,120f,i!=1)}),slot(Inserts.Kind.DELAY,"delay").copy(model="tape",extra2=3f),slot(Inserts.Kind.TUNE,"tune").copy(a=3f,b=1f,c=0f))
  val p=MixChainPresets.capture(emptyList()," Vocal ",a)
  assertEquals("Vocal",p.name)
  assertEquals(listOf(p),MixChainPresets.decode(MixChainPresets.encode(listOf(p))))
  assertTrue(MixChainPresets.duplicate(listOf(p)," vocal "))
  assertEquals(a,FxSlotCodec.decodeSlots(JSONObject().put("inserts",FxSlotCodec.encodeSlots(a))))
 }
 @Test fun applyPreservesTargetAndSourceAndCreatesFreshIds(){
  val source=listOf(slot(Inserts.Kind.OPTO,"a"),slot(Inserts.Kind.COMP,"b").copy(enabled=false))
  val target=listOf(slot(Inserts.Kind.REVERB,"r"))
  val rack=MixRack.State().edit(1){it.copy(inserts=source)}.edit(2){it.copy(name="Voz",inserts=target,gain=.7f,pan=-.3f,mute=true,sidechain=1,fxBypass=true)}.assign("audio",2)
  val p=MixChainPresets.capture(emptyList(),"Vocal",source)
  val after=MixChainPresets.apply(rack,2,p,false)
  val copied=after.channel(2).inserts
  assertEquals(source,copied.mapIndexed{i,s->s.copy(id=source[i].id)})
  assertTrue(copied.none{it.id in source.map{v->v.id}})
  assertEquals(rack.channel(2),after.channel(2).copy(inserts=target))
  assertEquals(rack.channel(1),after.channel(1));assertEquals(rack.assignments,after.assignments)
  val appended=MixChainPresets.apply(rack,2,p,true)
  assertEquals(target.first(),appended.channel(2).inserts.first())
  assertEquals(3,appended.channel(2).inserts.size)
 }
 @Test fun limitsMasterAndCorruptStorage(){
  val tune=MixChainPresets.capture(emptyList(),"Tune",listOf(slot(Inserts.Kind.TUNE,"t")))
  assertNotNull(MixChainPresets.problem(0,emptyList(),tune,false))
  val full=List(10){slot(Inserts.Kind.COMP,"c"+it)}
  assertNotNull(MixChainPresets.problem(2,full,tune,true))
  assertNull(MixChainPresets.problem(2,full,tune,false))
  val raw=JSONObject(MixChainPresets.encode(listOf(tune)))
  raw.getJSONArray("presets").getJSONObject(0).getJSONArray("inserts").getJSONObject(0).put("kind","UNKNOWN")
  assertTrue(runCatching{MixChainPresets.decode(raw.toString())}.isFailure)
  assertTrue(runCatching{MixChainPresets.decode("{")}.isFailure)
  assertTrue(runCatching{MixChainPresets.capture(listOf(tune),"tune",full)}.isFailure)
 }
 @Test fun legacyProjectDecode(){
  val s=slot(Inserts.Kind.MULTIBAND,"m")
  val a=FxSlotCodec.encodeSlots(listOf(s))
  a.getJSONObject(0).remove("compressionBands")
  assertEquals(listOf(s),FxSlotCodec.decodeSlots(JSONObject().put("inserts",a)))
 }
}
