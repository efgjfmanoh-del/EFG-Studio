package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class CompressorSuiteProTest {
 @Test fun allModelsControlAndBypass(){
  for(kind in listOf(Inserts.Kind.FET,Inserts.Kind.VCA,Inserts.Kind.VARIMU)){
   val s=Inserts.newSlot("x",kind).let{if(kind==Inserts.Kind.FET)it.copy(a=6f)else it.copy(a=-32f)}
   fun run(slot:Inserts.Slot):Pair<Float,Float>{val l=FloatArray(48000){16000f};val r=l.copyOf();return Inserts.Chain().use{it.process(listOf(slot),l,r,l.size);l.last() to it.reductionDb("x")}}
   val on=run(s);assertTrue(kind.name,on.first.isFinite()&&on.second>1f);assertEquals(16000f,run(s.copy(enabled=false)).first,.01f);assertEquals(16000f,run(s.copy(mix=0f)).first,.01f)
  }
 }
 @Test fun kneeAndIndependentBandSettings(){
  assertEquals(0f,AnalogCompressor.gainReduction(-24f,-18f,4f,0f),.001f)
  assertTrue(AnalogCompressor.gainReduction(-18f,-18f,4f,8f)>0f)
  val s=Inserts.newSlot("m",Inserts.Kind.MULTIBAND)
  val b=List(3){Inserts.bandDynamics(s,it)};val edited=s.copy(compressionBands=b.mapIndexed{i,v->if(i==0)v.copy(threshold=-42f)else v.copy(enabled=false)})
  val l=FloatArray(24000){(14000*sin(2*PI*80*it/48000)).toFloat()};val r=l.copyOf()
  Inserts.Chain().use{it.process(listOf(edited),l,r,l.size);assertTrue(it.reductionDb("m/0")>3f);assertEquals(0f,it.reductionDb("m/1"),.01f);assertEquals(0f,it.reductionDb("m/2"),.01f)}
  assertEquals(s.a,Inserts.bandDynamics(s,2).threshold,.001f)
 }
}
