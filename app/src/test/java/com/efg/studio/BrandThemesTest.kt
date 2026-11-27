package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class BrandThemesTest {
 private fun lum(c:Long):Double{fun f(s:Int):Double{val x=((c shr s) and 255L)/255.0;return if(x<=.04045)x/12.92 else ((x+.055)/1.055).pow(2.4)};return .2126*f(16)+.7152*f(8)+.0722*f(0)}
 private fun contrast(a:Long,b:Long):Double=(max(lum(a),lum(b))+.05)/(min(lum(a),lum(b))+.05)
 @Test fun coloredSurfacesAndReadableContent(){
  assertEquals(3,BrandThemes.all.map{it.bg}.distinct().size)
  assertEquals(3,BrandThemes.all.map{it.card}.distinct().size)
  for(t in BrandThemes.all){
   assertNotEquals(EmeraldPalette.BG,t.bg);assertNotEquals(EmeraldPalette.CARD,t.card)
   assertTrue(t.id,contrast(t.text,t.bg)>=4.5);assertTrue(t.id,contrast(t.text,t.card)>=4.5)
   assertTrue(t.id,contrast(t.muted,t.card)>=4.5);assertTrue(t.id,contrast(t.onAccent,t.primary)>=4.5)
   assertEquals(t.bg,t.swatches.first());assertEquals(t.card,t.swatches[1])
  }
  assertEquals(0xFF0B3023L,BrandThemes.ESMERALDA.bg)
  assertEquals(0xFF300B0EL,BrandThemes.FENIX.bg)
  assertEquals(0xFF30270BL,BrandThemes.GIRASSOL.bg)
 }
}
