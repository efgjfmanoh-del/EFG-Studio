package com.efg.studio

import kotlin.math.*

/** Independent implementation of the published YIN CMND estimator (de Cheveigné & Kawahara, 2002).
 * Fixed 50 ms at 8 kHz. Scratch allocated once per insert; only analysis samples are read.
 * Optional multi-threshold candidate selection with bounded causal continuity. Not full pYIN/Viterbi. Confidence is periodicity, not a calibrated probability.
 */
internal class YinPitchDetector {
 private val cmnd=DoubleArray(109)
 private val thresholds=doubleArrayOf(.08,.12,.16,.20)
 private val candidates=DoubleArray(4)
 private val confidence=DoubleArray(4)
 private var previousHz=0.0
 fun reset(){previousHz=0.0}
 fun estimate(x:DoubleArray,stabilize:Boolean=false):Pair<Double,Double>?{
  require(x.size==400)
  var sum=0.0;var sq=0.0
  for(v in x){if(!v.isFinite()){reset();return null};sum+=v;sq+=v*v}
  val mean=sum/x.size
  if(sqrt((sq/x.size-mean*mean).coerceAtLeast(0.0))<.0007){reset();return null}
  cmnd[0]=1.0;var running=0.0
  val comparisons=x.size-cmnd.lastIndex
  for(lag in 1..cmnd.lastIndex){
   var difference=0.0
   for(i in 0 until comparisons){val e=x[i]-x[i+lag];difference+=e*e}
   running+=difference
   cmnd[lag]=if(running>1e-20)difference*lag/running else 1.0
  }
  candidates.fill(0.0);confidence.fill(0.0)
  for(lag in 9 until cmnd.lastIndex){
   val a=cmnd[lag-1];val b=cmnd[lag];val c=cmnd[lag+1]
   if(b>(if(stabilize).20 else .16)||b>a||b>c)continue
   val denom=a-2*b+c
   val offset=if(abs(denom)>1e-12)(.5*(a-c)/denom).coerceIn(-.5,.5)else 0.0
   val hz=8000.0/(lag+offset)
   if(hz !in 75.0..850.0)continue
   val certainty=(1-b).coerceIn(0.0,1.0)
   if(!stabilize){previousHz=hz;return hz to certainty}
   for(i in thresholds.indices)if(candidates[i]==0.0&&b<=thresholds[i]){candidates[i]=hz;confidence[i]=certainty}
  }
  val chosen=if(stabilize)CausalPitchChoice.choose(candidates,previousHz)else -1
  if(chosen<0){reset();return null}
  previousHz=candidates[chosen]
  return previousHz to confidence[chosen]
 }
}
