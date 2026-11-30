package com.efg.studio

import kotlin.math.*

/** Independent implementation of the published YIN CMND estimator (de Cheveigné & Kawahara, 2002).
 * Fixed 50 ms at 8 kHz. Scratch allocated once per insert; only analysis samples are read.
 * No pYIN/Viterbi or proprietary algorithms. Confidence is periodicity, not a calibrated probability.
 */
internal class YinPitchDetector {
 private val cmnd=DoubleArray(109)
 fun estimate(x:DoubleArray):Pair<Double,Double>?{
  require(x.size==400)
  var sum=0.0;var sq=0.0
  for(v in x){if(!v.isFinite())return null;sum+=v;sq+=v*v}
  val mean=sum/x.size
  if(sqrt((sq/x.size-mean*mean).coerceAtLeast(0.0))<.0007)return null
  cmnd[0]=1.0;var running=0.0
  val comparisons=x.size-cmnd.lastIndex
  for(lag in 1..cmnd.lastIndex){
   var difference=0.0
   for(i in 0 until comparisons){val e=x[i]-x[i+lag];difference+=e*e}
   running+=difference
   cmnd[lag]=if(running>1e-20)difference*lag/running else 1.0
  }
  for(lag in 9 until cmnd.lastIndex){
   val a=cmnd[lag-1];val b=cmnd[lag];val c=cmnd[lag+1]
   if(b>.16||b>a||b>c)continue
   val denom=a-2*b+c
   val offset=if(abs(denom)>1e-12)(.5*(a-c)/denom).coerceIn(-.5,.5)else 0.0
   val hz=8000.0/(lag+offset)
   if(hz in 75.0..850.0)return hz to (1-b).coerceIn(0.0,1.0)
  }
  return null
 }
}
