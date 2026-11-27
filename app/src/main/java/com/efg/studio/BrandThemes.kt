package com.efg.studio

/** Tinted dark surfaces derived from the Godot Solarized base. Legacy indices remain fixed. */
object BrandThemes {
 data class Accent(val id:String,val bg:Long,val card:Long,val line:Long,val primary:Long,val light:Long,val container:Long,val onAccent:Long,val text:Long,val muted:Long,val deep:Long,val raised:Long,val description:String){
  val swatches get()=listOf(bg,card,line,primary,light,muted,text)
 }
 val ESMERALDA=Accent("esmeralda",0xFF0B3023L,0xFF104332L,0xFF1D5E48L,0xFF33D69BL,0xFF4FD8A7L,0xFF155840L,0xFF071A12L,0xFFE6F4F0L,0xFF8FC0B0L,0xFF071D16L,0xFF164C39L,"Verde esmeralda · base cromática Solarized")
 val FENIX=Accent("fenix",0xFF300B0EL,0xFF431014L,0xFF5E1D22L,0xFFF06A70L,0xFFFF777BL,0xFF68262DL,0xFF21090DL,0xFFF4E6E6L,0xFFC08F92L,0xFF1D0709L,0xFF4C171CL,"Vermelho fênix · base cromática Solarized")
 val GIRASSOL=Accent("girassol",0xFF30270BL,0xFF433810L,0xFF5E4F1DL,0xFFE9B62FL,0xFFFFD66BL,0xFF68531DL,0xFF221A05L,0xFFF4F2E6L,0xFFC0B68FL,0xFF1D1707L,0xFF4C4016L,"Amarelo girassol · base cromática Solarized")
 const val SPECTRUM_INPUT=0xFF90999FL
 val all=listOf(ESMERALDA,FENIX,GIRASSOL)
}
