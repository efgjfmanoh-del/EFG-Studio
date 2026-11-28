package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class GlueCompressorTest {
 @Test fun bassDetectorFilterAndStereoLink(){
  val s=Inserts.newSlot("glue",Inserts.Kind.COMP).copy(a=-24f,b=4f,attack=10f,release=120f,model="glue")
  fun measure(hz:Double):Float{
   val chain=Inserts.Chain()
   repeat(160){b->val l=FloatArray(256){j->(18000*sin(2*PI*hz*(b*256+j)/48000)).toFloat()};val r=FloatArray(256){l[it]*.5f};chain.process(listOf(s),l,r,256);for(j in l.indices)assertEquals(l[j]*.5f,r[j],.01f)}
   return chain.reductionDb(s.id)
  }
  assertTrue(measure(1000.0)>measure(25.0)+3f)
 }
}
