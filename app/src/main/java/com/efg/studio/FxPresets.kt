package com.efg.studio
object FxPresets {
 data class Preset(val name:String,val slot:Inserts.Slot)
 fun factory(kind:Inserts.Kind):List<Preset>{
  val s=Inserts.newSlot("preset",kind)
  fun p(name:String,slot:Inserts.Slot)=Preset(name,slot)
  return listOf(p("Padrão",s))+when(kind){
   Inserts.Kind.FILTER->listOf(p("Voz limpa",s.copy(a=90f)),p("Graves",s.copy(a=45f)))
   Inserts.Kind.EQ->listOf(p("Presença vocal",s.copy(a=-2f,b=1f,c=2f)),p("Console",s.copy(a=1f,b=-1f,c=1.5f,model="console")))
   Inserts.Kind.PARAMETRIC->listOf(p("Presença",s.copy(a=3200f,b=2f,c=.8f)),p("Reduzir caixa",s.copy(a=320f,b=-3f,c=1.5f)))
   Inserts.Kind.MULTI_EQ->listOf(p("EQ de partida",s.copy(bands=MultiEq.defaultBands())),p("Mix neutra",s.copy(bands=emptyList())))
   Inserts.Kind.OPTO->listOf(p("Vocal suave",s.copy(a=30f,b=2f)),p("Nivelamento firme",s.copy(a=55f,b=4f)),p("Limit",s.copy(a=45f,b=0f,c=1f)))
   Inserts.Kind.FET->listOf(p("Vocal rápido",s.copy(a=4f,b=4f,attack=.2f)),p("Picos firmes",s.copy(a=6f,b=8f,attack=.08f,release=60f)))
   Inserts.Kind.VCA->listOf(p("Bus suave",s.copy(a=-15f,b=2f,attack=30f)),p("Controle firme",s.copy(a=-24f,b=4f,extra=0f)))
   Inserts.Kind.VARIMU->listOf(p("Glue",s.copy(a=-14f,attack=40f)),p("Master suave",s.copy(a=-20f,b=1f,release=400f)))
   Inserts.Kind.COMP->listOf(p("Voz nivelada",s.copy(a=-20f,b=3f,attack=12f,release=120f)),p("Opto suave",s.copy(a=-24f,b=3f,attack=20f,release=220f,model="opto")),p("Bus Glue RMS",s.copy(a=-20f,b=2f,attack=30f,release=120f,model="glue")))
   Inserts.Kind.DRIVE->listOf(p("Toque leve",s.copy(a=.08f)),p("Cor forte",s.copy(a=.45f)))
   Inserts.Kind.DYNAMIC_EQ->listOf(p("Presença",s.copy(a=3200f,b=-24f,extra=4f)),p("Grave controlado",s.copy(a=160f,b=-20f,extra=6f)))
   Inserts.Kind.MULTIBAND->listOf(p("Bus suave",s.copy(a=-18f,b=1.5f)),p("Vocal firme",s.copy(a=-24f,b=3f)))
   Inserts.Kind.REVERB->listOf(p("Sala vocal",s.copy(a=.4f,b=.9f,mix=.17f)),p("Hall",s.copy(a=1f,b=3.2f,mix=.25f)),p("Plate",s.copy(a=.8f,b=2.2f,mix=.22f,model="plate")))
   Inserts.Kind.DELAY->listOf(p("Slap",s.copy(a=95f,b=.15f,c=0f,mix=.2f,extra2=0f)),p("Echo estéreo",s.copy(b=.4f,c=1f,extra2=2f)),p("Tape echo",s.copy(a=280f,b=.45f,extra=.6f,model="tape")))
   Inserts.Kind.CHORUS->listOf(p("Dupla discreta",s.copy(a=.5f,b=2f,mix=.18f)),p("BBD",s.copy(a=.9f,b=5f,mix=.28f,model="bbd")))
   Inserts.Kind.DEESSER->listOf(p("Voz suave",s.copy(a=6200f,b=-23f,extra=4f)),p("Sibilância forte",s.copy(a=7600f,b=-30f,extra=9f)))
   Inserts.Kind.GATE->listOf(p("Limpeza leve",s.copy(a=-55f,b=12f)),p("Expander",s.copy(a=-45f,b=18f,model="expander")))
   Inserts.Kind.SATURATOR->listOf(p("Válvula",s.copy(a=5f,c=3f,model="tube")),p("Console",s.copy(a=7f,c=4f,model="console")),p("Fita",s.copy(a=8f,c=5f,model="tape")))
   Inserts.Kind.LIMITER->listOf(p("Pico seguro",s.copy(a=-1f,b=0f)),p("Soft clip",s.copy(a=-1f,b=3f,model="soft")))
   Inserts.Kind.TUNE->listOf(p("Natural",s.copy(mix=.55f,attack=120f)),p("Melódico",s.copy(mix=.85f,attack=50f)),p("Hard Tune",s.copy(mix=1f,attack=0f)))
   Inserts.Kind.WIDTH->listOf(p("Mono",s.copy(a=0f)),p("Aberto",s.copy(a=1.3f)))
  }
 }
 fun models(kind:Inserts.Kind)=factory(kind).filter{it.slot.model.isNotBlank()}
 fun label(s:Inserts.Slot)=if(s.model==ReferenceMixPresets.FILTERED_DELAY)"EFG Filtered Stereo Delay" else if(s.model==ReferenceMixPresets.STEREO_TREMOLO)"EFG Stereo Tremolo" else if(s.model==ReferenceMixPresets.AMBIENCE)"EFG Medium Ambience" else if(s.model==ReferenceMixPresets.GAIN)"EFG Gain" else PluginVariants.names[s.model]?:models(s.kind).firstOrNull{it.slot.model==s.model}?.let{"EFG "+it.name}?:s.kind.label
 fun forSlot(s:Inserts.Slot)=if(s.model in PluginVariants.names)listOf(Preset("Padrão",PluginVariants.create(s.id,s.kind,s.model)))else factory(s.kind)
 fun apply(current:Inserts.Slot,preset:Inserts.Slot):Inserts.Slot{require(current.kind==preset.kind);return if(current.kind==Inserts.Kind.TUNE)preset.copy(id=current.id,enabled=current.enabled,a=current.a,b=current.b,c=current.c,extra=current.extra,tuneExcluded=current.tuneExcluded,blend=if(preset.attack==0f&&preset.mix>=.999f)1f else current.blend)else preset.copy(id=current.id,enabled=current.enabled,blend=current.blend)}
}
