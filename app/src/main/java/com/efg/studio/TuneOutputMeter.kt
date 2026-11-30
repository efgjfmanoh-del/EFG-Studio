package com.efg.studio

import kotlin.math.*

/** Independent post-insert pitch meter, inspired by the published YIN difference/CMND method.
 * Executed on the analysis worker, not the audio thread. No feedback into the correction DSP.
 * Reference: de Cheveigné & Kawahara, JASA 111 (2002), 1917–1930.
 */
object TuneOutputMeter {
 const val FRAMES=2400
 private const val RATE=8000.0
 private const val N=400
 private const val MAX_LAG=115
 data class Reading(val hz:Double,val midi:Double,val cents:Double,val confidence:Double)
 fun measure(left:FloatArray,right:FloatArray):Reading?{
  if(left.size<FRAMES||right.size!=left.size)return null
  val x=DoubleArray(N)
  val start=left.size-FRAMES
  for(i in 0 until N){
   var sum=0.0
   for(j in 0..5){val p=start+i*6+j;val l=left[p];val r=right[p];if(!l.isFinite()||!r.isFinite())return null;sum+=(l.toDouble()+r)/65536.0}
   x[i]=sum/6
  }
  val mean=x.average()
  val rms=sqrt(x.sumOf{(it-mean)*(it-mean)}/N)
  if(rms<.0007)return null
  val cmnd=DoubleArray(MAX_LAG+1){1.0};var running=0.0
  for(lag in 1..MAX_LAG){
   var d=0.0
   for(i in 0 until N-MAX_LAG){val e=x[i]-x[i+lag];d+=e*e}
   running+=d
   if(running>1e-20)cmnd[lag]=lag*d/running
  }
  // First confident local minimum, rather than an arbitrary later harmonic.
  for(lag in 8 until MAX_LAG){
   val a=cmnd[lag-1];val b=cmnd[lag];val c=cmnd[lag+1]
   if(b>.20||b>a||b>c)continue
   val den=a-2*b+c
   val offset=if(abs(den)>1e-12)(.5*(a-c)/den).coerceIn(-.5,.5)else 0.0
   val hz=RATE/(lag+offset)
   if(hz !in 75.0..850.0)continue
   val midi=69+12*log2(hz/440)
   return Reading(hz,midi,100*(midi-midi.roundToInt()),(1-b).coerceIn(0.0,1.0))
  }
  return null
 }
}
