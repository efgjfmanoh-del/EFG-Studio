package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class FxAnalysisTest {
 @Test fun fftFindsActualTone(){
  val bin=43;val signal=FloatArray(FxAnalysis.N){i->(16384*sin(2*PI*bin*i/FxAnalysis.N)).toFloat()}
  val s=FxAnalysis.spectrum(signal);assertEquals(bin,s.indices.maxBy{s[it]});assertTrue(abs(s[bin]+6.02)<.2)
 }
 @Test fun bellResponseMatchesProcessor(){
  val slot=Inserts.newSlot("bell",Inserts.Kind.PARAMETRIC).copy(a=1000f,b=6f,c=1f)
  assertEquals(6.0,FxAnalysis.response(slot,1000.0),.001)
  val l=FloatArray(4800){i->(1000*sin(2*PI*1000*i/48000)).toFloat()};val r=l.copyOf();Inserts.Chain().process(listOf(slot),l,r,l.size)
  val rms=sqrt(l.takeLast(2400).map{it.toDouble()*it}.average());assertEquals(6.0,20*log10(rms/(1000/sqrt(2.0))),.05)
 }
}
