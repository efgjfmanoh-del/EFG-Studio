package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class SlotIntensityTest{
 @Test fun everyKindHasIndependentHostBlend(){
  for(k in Inserts.Kind.entries){val s=Inserts.newSlot("x",k);val t=Inserts.intensity(s,.25f);assertEquals(k.name,s.mix,t.mix,0f);assertEquals(k.name,s.attack,t.attack,0f);assertEquals(.25f,Inserts.intensity(t),0f);assertEquals(.25f,FxPresets.apply(t,FxPresets.factory(k).first().slot).blend,0f)}
 }
 @Test fun wetDryInterpolationAndDryExact(){
  val a=FloatArray(2048){(10000*sin(it*.13)).toFloat()}
  for(k in Inserts.Kind.entries.filter{it!=Inserts.Kind.TUNE}){
   val s=Inserts.newSlot("x",k);fun render(b:Float):FloatArray{val l=a.copyOf();Inserts.Chain().use{it.process(listOf(s.copy(blend=b)),l,a.copyOf(),l.size)};return l}
   val wet=render(1f);val dry=render(0f);val half=render(.5f);assertArrayEquals(k.name,a,dry,0f);for(i in a.indices)assertEquals(k.name,(a[i]+wet[i])*.5f,half[i],.02f)
  }
 }
 @Test fun tuneZeroBlendKeepsNominalLatency(){
  val n=LiveTuneShift.DELAY+512;val a=FloatArray(n);a[0]=10000f;val l=a.copyOf();val r=a.copyOf()
  val s=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(blend=0f)
  Inserts.Chain().use{it.process(listOf(s),l,r,n)}
  assertEquals(10000f,l[LiveTuneShift.DELAY],0f);assertEquals(0f,l[0],0f);assertArrayEquals(l,r,0f)
 }
}
