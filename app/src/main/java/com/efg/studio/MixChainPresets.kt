package com.efg.studio

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Offline, channel-independent ordered insert presets. No audio or routing references. */
object MixChainPresets {
 const val MAX_PRESETS=100
 data class Entry(val id:String,val name:String,val slots:List<Inserts.Slot>)
 fun name(raw:String)=raw.trim().take(64)
 fun duplicate(entries:List<Entry>,raw:String)=entries.any{it.name.equals(name(raw),ignoreCase=true)}
 fun capture(entries:List<Entry>,raw:String,slots:List<Inserts.Slot>):Entry{
  val n=name(raw);require(n.isNotEmpty()&&!duplicate(entries,n)&&entries.size<MAX_PRESETS)
  require(slots.isNotEmpty()&&slots.size<=MixRack.SLOTS)
  return Entry(UUID.randomUUID().toString(),n,slots.map{it.copy(bands=it.bands.toList(),compressionBands=it.compressionBands.toList())})
 }
 fun encode(entries:List<Entry>):String{
  require(entries.size<=MAX_PRESETS)
  return JSONObject().put("version",1).put("presets",JSONArray().also{a->entries.forEach{p->a.put(JSONObject().put("id",p.id).put("name",p.name).put("inserts",FxSlotCodec.encodeSlots(p.slots)))}}).toString()
 }
 /** Fail closed on malformed or unsupported stores; never silently drop effects or overwrite. */
 fun decode(raw:String?):List<Entry>{
  if(raw==null)return emptyList()
  val root=JSONObject(raw);require(root.getInt("version")==1)
  val a=root.getJSONArray("presets");require(a.length()<=MAX_PRESETS)
  val result=ArrayList<Entry>()
  for(i in 0 until a.length()){
   val o=a.getJSONObject(i);val id=o.getString("id");val n=o.getString("name")
   val count=o.getJSONArray("inserts").length();val slots=FxSlotCodec.decodeSlots(o)?:error("Cadeia inválida")
   require(id.isNotBlank()&&result.none{it.id==id}&&n.isNotBlank()&&n==name(n)&&!duplicate(result,n))
   require(count in 1..MixRack.SLOTS&&slots.size==count&&slots.map{it.id}.distinct().size==count)
   result.add(Entry(id,n,slots))
  }
  return result
 }
 fun problem(channel:Int,current:List<Inserts.Slot>,preset:Entry,append:Boolean):String?=when{
  channel !in 0 until MixRack.COUNT->"Canal inválido."
  preset.slots.isEmpty()||preset.slots.size>MixRack.SLOTS->"Cadeia inválida."
  preset.id in setOf(MobileMixPresets.CLEAN,MobileMixPresets.LOUD)&&channel!=0->"Este preset é para o canal Master."
  preset.id==MobileMixPresets.BEAT&&channel==0->"Escolha o canal do beat, não o Master."
  channel==0&&preset.slots.any{it.kind==Inserts.Kind.TUNE}->"O Master não aceita afinação vocal. Escolha outro canal."
  append&&current.size+preset.slots.size>MixRack.SLOTS->"Não há slots livres suficientes (máximo 10)."
  else->null
 }
 fun apply(state:MixRack.State,channel:Int,preset:Entry,append:Boolean):MixRack.State{
  val current=state.channel(channel).inserts
  require(problem(channel,current,preset,append)==null)
  val copied=preset.slots.map{it.copy(id=UUID.randomUUID().toString(),bands=it.bands.toList(),compressionBands=it.compressionBands.toList())}
  return state.edit(channel){it.copy(inserts=(if(append)current else emptyList())+copied)}.also{it.order()}
 }
}
