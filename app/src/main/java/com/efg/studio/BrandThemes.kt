package com.efg.studio
/** Same accent values as the EFG Theme Kit 1.0. Keep legacy theme indices. */
object BrandThemes {
 data class Accent(val id:String,val primary:Long,val light:Long,val line:Long,val container:Long,val onAccent:Long,val description:String){
  val swatches get()=listOf(EmeraldPalette.BG,EmeraldPalette.CARD,primary,light,EmeraldPalette.MUTED,EmeraldPalette.TEXT,EmeraldPalette.GOLD)
 }
 val ESMERALDA=Accent("esmeralda",EmeraldPalette.PRIMARY,EmeraldPalette.LIGHT,EmeraldPalette.LINE,EmeraldPalette.CONTAINER,EmeraldPalette.ON_ACCENT,"Grafite · verde esmeralda · dourado")
 val FENIX=Accent("fenix",0xFFF06A70L,0xFFFF777BL,0xFF78585BL,0xFF482528L,0xFF21090DL,"Grafite · vermelho fênix · dourado")
 val GIRASSOL=Accent("girassol",0xFFE9B62FL,0xFFFFD66BL,0xFF73664BL,0xFF44371DL,0xFF221A05L,"Grafite · amarelo girassol · dourado")
 val all=listOf(ESMERALDA,FENIX,GIRASSOL)
}
