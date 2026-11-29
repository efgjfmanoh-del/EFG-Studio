package com.efg.studio
object TrackIdentity{
 data class Preset(val name:String,val color:Long,val icon:String)
 val groups=linkedMapOf(
 "Vocal" to listOf(Preset("Vocal principal",0xFF33D69BL,"mic"),Preset("Backing vocal",0xFFE9B62FL,"mic"),Preset("Ad-libs",0xFFB49DF8L,"mic"),Preset("Dobra vocal",0xFFF06A70L,"mic"),Preset("Harmonia",0xFF4FB0D8L,"mic"),Preset("Coral",0xFFF08C60L,"mic")),
 "Beat / Áudio" to listOf("Beat","Instrumental","Sample","Loop","Áudio").map{Preset(it,0xFF4FB0D8L,"audio")},
 "Percussão" to listOf("Kick","Snare","Hi-Hat","808","Percussão").map{Preset(it,0xFFE1A54AL,"drum")},
 "Instrumento" to listOf("Piano","Guitarra","Baixo","Synth","Instrumento").map{Preset(it,0xFF49C5C8L,"instrument")},
 "Pista livre" to listOf(Preset("Pista sem nome",0xFFA6B1B8L,"audio")))
 // Existing identities stay available for old projects, but creation is restricted to recording/import.
 val studioGroups=groups.filterKeys{it in setOf("Vocal","Beat / Áudio","Pista livre")}.mapValues{(key,items)->if(key=="Beat / Áudio")items.filter{it.name in setOf("Beat","Instrumental","Áudio")}else items}
 fun defaultColor(name:String,fallback:Long)=groups.values.flatten().firstOrNull{it.name.equals(name,true)}?.color?:fallback
}
