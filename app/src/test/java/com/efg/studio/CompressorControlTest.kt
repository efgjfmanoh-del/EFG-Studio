package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class CompressorControlTest{
 @Test fun attackReleaseWetAndActualReduction(){
  val n=256;val slot=Inserts.newSlot("comp",Inserts.Kind.COMP).copy(a=-24f,b=6f,attack=1f,release=20f)
  val chain=Inserts.Chain()
  repeat(40){val l=FloatArray(n){16000f};val r=l.copyOf();chain.process(listOf(slot),l,r,n)}
  val gr=chain.reductionDb("comp");assertTrue(gr>10f)
  val dry=FloatArray(n){16000f};chain.process(listOf(slot.copy(mix=0f)),dry,dry.copyOf(),n);assertEquals(16000f,dry.last(),.01f)
  repeat(40){val silence=FloatArray(n);chain.process(listOf(slot),silence,silence.copyOf(),n)}
  assertTrue(chain.reductionDb("comp")<gr)
  val other=Inserts.Chain();assertEquals(0f,other.reductionDb("comp"),.001f)
 }
}
