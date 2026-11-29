package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class PluginVariantsTest{
 @Test fun allVariantsProcessAndBypass(){
  for(category in listOf("Equalizadores","Saturação","Modulação"))for((k,m) in PluginVariants.choices(category)){
   var s=PluginVariants.create(m,k,m)
   if(m==PluginVariants.PASSIVE)s=PluginVariants.edit(s,"lb"){it.copy(gain=6f)}
   if(m==PluginVariants.GRAPHIC)s=PluginVariants.edit(s,"g5"){it.copy(gain=6f)}
   val a=FloatArray(8192){(8000*sin(it*.13)+2000*sin(it*.93)).toFloat()};val l=a.copyOf();val r=a.copyOf()
   Inserts.Chain().use{it.process(listOf(s),l,r,l.size)}
   assertTrue(m,l.all{it.isFinite()}&&r.all{it.isFinite()});assertTrue(m,l.indices.any{abs(l[it]-a[it])>1})
   val dry=a.copyOf();Inserts.Chain().use{it.process(listOf(s.copy(enabled=false)),dry,a.copyOf(),dry.size)};assertArrayEquals(a,dry,0f)
  }
 }
 @Test fun multibandZeroMixAndAirZeroNeutral(){
  val a=FloatArray(2048){(10000*sin(it*.7)).toFloat()}
  for(m in listOf(PluginVariants.MULTI,PluginVariants.AIR)){val s=PluginVariants.create(m,Inserts.Kind.SATURATOR,m).copy(mix=0f);val l=a.copyOf();Inserts.Chain().use{it.process(listOf(s),l,a.copyOf(),l.size)};assertArrayEquals(a,l,.01f)}
 }
}
