package com.efg.studio
import kotlin.math.*
object PluginVariants {
 const val PASSIVE="efg-passive";const val GRAPHIC="efg-graphic";const val MULTI="efg-multi-sat";const val AIR="efg-air"
 val drives=listOf("forge","tube-stack","tape-color")
 val mods=listOf("flanger","phaser","tremolo","auto-pan","vibrato")
 val names=mapOf(PASSIVE to "EFG Passive EQ",GRAPHIC to "EFG Graphic EQ 10",MULTI to "EFG Harmonic Spectrum",AIR to "EFG Air Lift","forge" to "EFG Drive Forge","tube-stack" to "EFG Tube Stack","tape-color" to "EFG Tape Color","flanger" to "EFG Jet Flanger","phaser" to "EFG Phase Orbit","tremolo" to "EFG Tremolo","auto-pan" to "EFG Auto Pan","vibrato" to "EFG Vibrato")
 val freqs=listOf(31f,63f,125f,250f,500f,1000f,2000f,4000f,8000f,16000f)
 fun analog(s:Inserts.Slot)=s.kind==Inserts.Kind.MULTI_EQ&&s.model in listOf(PASSIVE,GRAPHIC)
 fun choices(category:String)=when(category){"Equalizadores"->listOf(Inserts.Kind.MULTI_EQ to PASSIVE,Inserts.Kind.MULTI_EQ to GRAPHIC);"Saturação"->(drives+MULTI+AIR).map{Inserts.Kind.SATURATOR to it};"Modulação"->mods.map{Inserts.Kind.CHORUS to it};else->emptyList()}
 fun create(id:String,k:Inserts.Kind,m:String):Inserts.Slot=when(m){
 PASSIVE->Inserts.Slot(id,k,model=m,bands=listOf(MultiEq.Band("lb",MultiEq.Type.LOW_SHELF,60f),MultiEq.Band("la",MultiEq.Type.LOW_SHELF,120f),MultiEq.Band("hb",MultiEq.Type.BELL,8000f,q=.7f),MultiEq.Band("ha",MultiEq.Type.HIGH_SHELF,10000f)))
 GRAPHIC->Inserts.Slot(id,k,model=m,bands=freqs.mapIndexed{i,h->MultiEq.Band("g"+i,hz=h,q=.65f)})
 MULTI->Inserts.Slot(id,k,model=m,a=250f,b=3000f,mix=1f,bands=List(3){i->MultiEq.Band("sat"+i,gain=6f,range=18f)})
 AIR->Inserts.Slot(id,k,model=m,a=15f,b=15f,c=0f,mix=1f)
 in drives->Inserts.newSlot(id,k).copy(model=m,a=12f,b=-3f,c=if(m=="tube-stack")1f else if(m=="tape-color")2f else 0f,attack=20f,release=20000f,mix=1f)
 in mods->Inserts.newSlot(id,k).copy(model=m,a=.6f,b=50f,mix=.65f,extra=.35f)
 else->Inserts.newSlot(id,k).copy(model=m)
 }
 fun band(s:Inserts.Slot,id:String)=s.bands.firstOrNull{it.id==id}?:create(s.id,s.kind,s.model).bands.first{it.id==id}
 fun edit(s:Inserts.Slot,id:String,f:(MultiEq.Band)->MultiEq.Band)=s.copy(bands=create(s.id,s.kind,s.model).bands.map{val b=band(s,it.id);if(b.id==id)f(b)else b})
 fun effective(s:Inserts.Slot)=create(s.id,s.kind,s.model).bands.map{val b=band(s,it.id);if(s.model==GRAPHIC)it.copy(gain=b.gain.coerceIn(-12f,12f),q=if(s.extra>=.5f).95f else .65f+abs(b.gain)*.12f)else b.copy(type=it.type,dynamic=false,enabled=true,gain=if(b.id.endsWith("a"))b.gain.coerceIn(-12f,0f)else b.gain.coerceIn(0f,12f))}
}
