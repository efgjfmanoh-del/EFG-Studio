package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class EmeraldPaletteTest {
 private fun luminance(color:Long):Double{
  fun linear(shift:Int):Double{val x=((color shr shift) and 255L)/255.0;return if(x<=.04045)x/12.92 else ((x+.055)/1.055).pow(2.4)}
  return .2126*linear(16)+.7152*linear(8)+.0722*linear(0)
 }
 private fun contrast(a:Long,b:Long):Double{val x=luminance(a);val y=luminance(b);return (max(x,y)+.05)/(min(x,y)+.05)}
 @Test fun referenceColorsAndTextContrast(){
  assertEquals(listOf(0xFF1C1F24L,0xFF2A2F36L,0xFF18B57DL,0xFF33D69BL,0xFFB8C0C8L,0xFFF2F5F7L,0xFFC7A86CL),EmeraldPalette.SWATCHES)
  assertTrue(contrast(EmeraldPalette.TEXT,EmeraldPalette.BG)>=4.5)
  assertTrue(contrast(EmeraldPalette.MUTED,EmeraldPalette.CARD)>=4.5)
  assertTrue(contrast(EmeraldPalette.PRIMARY,EmeraldPalette.BG)>=4.5)
  assertTrue(contrast(EmeraldPalette.ON_ACCENT,EmeraldPalette.PRIMARY)>=4.5)
 }
}
