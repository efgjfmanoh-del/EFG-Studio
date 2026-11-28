package com.efg.studio
object TrackIdentity{
 data class Preset(val name:String,val color:Long,val icon:String)
 val groups=linkedMapOf(
 "Vocal" to listOf(Preset("Vocal principal",0xFF33D69BL,"mic"),Preset("Backing vocal",0xFFE9B62FL,"mic"),Preset("Ad-libs",0xFFB49DF8L,"mic"),Preset("Dobra vocal",0xFFF06A70L,"mic"),Preset("Harmonia",0xFF4FB0D8L,"mic"),Preset("Coral",0xFFF08C60L,"mic")),
 "Beat / Áudio" to listOf("Beat","Instrumental","Sample","Loop","Áudio").map{Preset(it,0xFF4FB0D8L,"audio")},
 "Pitch" to listOf("Pitch","Pitch vocal").map{Preset(it,0xFFB49DF8L,"pitch")},
 "Percussão" to listOf("Kick","Snare","Hi-Hat","808","Percussão").map{Preset(it,0xFFE1A54AL,"drum")},
 "Instrumento" to listOf("Piano","Guitarra","Baixo","Synth","Instrumento").map{Preset(it,0xFF49C5C8L,"instrument")},
 "Pista livre" to listOf(Preset("Pista sem nome",0xFFA6B1B8L,"audio")))
 fun defaultColor(name:String,fallback:Long)=groups.values.flatten().firstOrNull{it.name.equals(name,true)}?.color?:fallback
}
