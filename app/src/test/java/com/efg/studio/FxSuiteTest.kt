package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class FxSuiteTest{
 @Test fun allNewEffectsFiniteAndDryBypass(){
  val kinds=listOf(Inserts.Kind.DYNAMIC_EQ,Inserts.Kind.MULTIBAND,Inserts.Kind.REVERB,Inserts.Kind.DELAY,Inserts.Kind.CHORUS,Inserts.Kind.DEESSER,Inserts.Kind.GATE,Inserts.Kind.SATURATOR,Inserts.Kind.LIMITER,Inserts.Kind.WIDTH)
  for(k in kinds){val s=Inserts.newSlot("x",k);val chain=Inserts.Chain();val input=FloatArray(256){i->(10000*sin(i*.3)).toFloat()}
   repeat(20){val l=input.copyOf();val r=input.copyOf();chain.process(listOf(s),l,r,l.size);assertTrue(k.name,l.all{it.isFinite()}&&r.all{it.isFinite()})}
   val l=input.copyOf();val r=input.copyOf();chain.process(listOf(s.copy(enabled=false)),l,r,l.size);assertArrayEquals(input,l,0f)
  }
 }
 @Test fun delayEchoAndLimiterCeiling(){
  val chain=Inserts.Chain();val s=Inserts.newSlot("d",Inserts.Kind.DELAY).copy(a=10f,b=0f,mix=1f)
  val l=FloatArray(1024);l[0]=10000f;val r=l.copyOf();chain.process(listOf(s),l,r,l.size);assertEquals(0f,l[0],.01f);assertEquals(10000f,l[480],.01f)
  val limit=Inserts.newSlot("lim",Inserts.Kind.LIMITER).copy(a=-6f,b=6f);val x=FloatArray(256){30000f};chain.process(listOf(limit),x,x.copyOf(),x.size);assertTrue(x.all{abs(it)<=16424f})
 }
 @Test fun tapMeasuresOnlySelectedInsert(){
  val l=FloatArray(256){10000f};val r=l.copyOf();val tap=Inserts.Chain.Tap("eq",FloatArray(256),FloatArray(256),FloatArray(256),FloatArray(256))
  val eq=Inserts.newSlot("eq",Inserts.Kind.EQ).copy(a=-6f,b=-6f,c=-6f)
  Inserts.Chain().process(listOf(eq,Inserts.newSlot("drive",Inserts.Kind.DRIVE)),l,r,l.size,tap)
  assertTrue(tap.found);assertEquals(10000f,tap.preL.last(),.01f);assertEquals(5011.87f,tap.postL.last(),.2f)
  assertTrue(abs(l.last()-tap.postL.last())>100f)
 }
 @Test fun widthMonoAndDynamicReduction(){
  val l=FloatArray(256){10000f};val r=FloatArray(256){-10000f};Inserts.Chain().process(listOf(Inserts.newSlot("w",Inserts.Kind.WIDTH).copy(a=0f)),l,r,l.size);assertTrue(l.all{it==0f}&&r.all{it==0f})
  val chain=Inserts.Chain();val s=Inserts.newSlot("dyn",Inserts.Kind.DYNAMIC_EQ).copy(a=1000f,b=-40f,extra=12f)
  repeat(60){val x=FloatArray(256){i->(16000*sin(2*PI*1000*(it*256+i)/48000)).toFloat()};chain.process(listOf(s),x,x.copyOf(),256)}
  assertTrue(chain.reductionDb("dyn")>3f)
 }
 @Test fun reverbHasStereoDiffusedTailAndDryMix(){
  val n=16384;val source=FloatArray(n);source[0]=10000f
  val s=Inserts.newSlot("room",Inserts.Kind.REVERB).copy(mix=1f)
  val l=source.copyOf();val r=FloatArray(n);Inserts.Chain().process(listOf(s),l,r,n)
  assertTrue(l.drop(1).any{abs(it)>1f});assertTrue(r.any{abs(it)>1f});assertFalse(l.contentEquals(r))
  assertTrue(l.all{it.isFinite()}&&r.all{it.isFinite()})
  val dry=source.copyOf();Inserts.Chain().process(listOf(s.copy(mix=0f)),dry,FloatArray(n),n);assertArrayEquals(source,dry,0f)
 }
}
