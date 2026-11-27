package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class MultiEqTest {
 @Test fun responseAndBandIsolation(){
  val b=MultiEq.Band("a",hz=1000f,gain=6f,q=1f)
  assertEquals(6.0,MultiEq.response(listOf(b),1000.0),.001)
  assertEquals(12.0,MultiEq.response(listOf(b,b.copy(id="b")),1000.0),.001)
  assertEquals(0.0,MultiEq.response(listOf(b.copy(enabled=false)),1000.0),.001)
  val l=FloatArray(9600){i->(1000*sin(2*PI*1000*i/48000)).toFloat()};val r=l.copyOf()
  val proc=MultiEq.Processor();proc.process(listOf(b),l,r,l.size)
  val rms=sqrt(l.takeLast(4800).map{it.toDouble()*it}.average());assertEquals(6.0,20*log10(rms/(1000/sqrt(2.0))),.05)
  for(type in MultiEq.Type.values()){val x=FloatArray(4800){i->(1000*sin(2*PI*1000*i/48000)).toFloat()};MultiEq.Processor().process(listOf(b.copy(type=type)),x,x.copyOf(),x.size);assertTrue(x.all{it.isFinite()})}
 }
 @Test fun stereoMeterDoesNotCancelOppositePhase(){
  val l=FloatArray(FxAnalysis.N){i->(16384*sin(2*PI*43*i/FxAnalysis.N)).toFloat()};val r=FloatArray(l.size){-l[it]}
  val s=SignalMeter.spectrum(l,r);assertEquals(43,s.indices.maxBy{s[it]})
  val meter=SignalMeter.measure(l,r);assertEquals(-6.02f,meter.peakL,.1f);assertEquals(-9.03f,meter.rmsR,.1f)
 }
}
