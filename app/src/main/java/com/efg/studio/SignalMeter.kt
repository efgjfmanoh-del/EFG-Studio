package com.efg.studio
import kotlin.math.*
/** Sample peak and unweighted RMS. Not LUFS or true peak. */
object SignalMeter {
 data class Level(val peakL:Float,val peakR:Float,val rmsL:Float,val rmsR:Float)
 private fun db(x:Double)=(20*log10(x.coerceAtLeast(1e-6))).toFloat()
 fun measure(l:FloatArray,r:FloatArray):Level {
  require(l.isNotEmpty()&&l.size==r.size)
  fun one(x:FloatArray):Pair<Float,Float>{var peak=0.0;var sum=0.0;for(v in x){val a=v.toDouble()/32768;peak=max(peak,abs(a));sum+=a*a};return db(peak) to db(sqrt(sum/x.size))}
  val a=one(l);val b=one(r);return Level(a.first,b.first,a.second,b.second)
 }
 fun spectrum(l:FloatArray,r:FloatArray):FloatArray{
  val a=FxAnalysis.spectrum(l);val b=FxAnalysis.spectrum(r)
  return FloatArray(a.size){i->(10*log10((10.0.pow(a[i]/10.0)+10.0.pow(b[i]/10.0))/2)).toFloat()}
 }
}
