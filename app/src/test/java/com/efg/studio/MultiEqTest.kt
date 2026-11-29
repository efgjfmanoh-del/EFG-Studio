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
 @Test fun dynamicBandReducesOnlyWhenEnabledAndAboveThreshold(){
  val band=MultiEq.Band("d",hz=1000f,dynamic=true,threshold=-32f,range=9f)
  fun run(b:MultiEq.Band,amp:Float,freq:Double):Pair<Float,Double>{val p=MultiEq.Processor();val l=FloatArray(24000){i->(amp*sin(2*PI*freq*i/48000)).toFloat()};p.process(listOf(b),l,l.copyOf(),l.size);return p.reduction("d") to sqrt(l.takeLast(4800).map{it.toDouble()*it}.average())}
  val loud=run(band,16000f,1000.0);val quiet=run(band,200f,1000.0);val off=run(band.copy(dynamic=false),16000f,1000.0);val distant=run(band.copy(q=6f),16000f,12000.0)
  assertTrue(loud.first>3f&&loud.first<=9f);assertTrue(loud.second<off.second*.8);assertEquals(0f,quiet.first,.1f);assertEquals(0f,off.first,.001f);assertTrue(distant.first<loud.first)
 }
 @Test fun stereoMeterDoesNotCancelOppositePhase(){
  val l=FloatArray(FxAnalysis.N){i->(16384*sin(2*PI*43*i/FxAnalysis.N)).toFloat()};val r=FloatArray(l.size){-l[it]}
  val s=SignalMeter.spectrum(l,r);assertEquals(43,s.indices.maxBy{s[it]})
  val meter=SignalMeter.measure(l,r);assertEquals(-6.02f,meter.peakL,.1f);assertEquals(-9.03f,meter.rmsR,.1f)
 }
}
