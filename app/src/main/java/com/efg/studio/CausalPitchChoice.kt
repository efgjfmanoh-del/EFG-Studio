package com.efg.studio
import kotlin.math.*

/** Small causal candidate selector, inspired by threshold distributions in pYIN.
 * Threshold weights are engineering priors, not learned or calibrated probabilities.
 * Bounded continuity bonus cannot override a decisive observation; no future frames. */
internal object CausalPitchChoice{
 private val prior=doubleArrayOf(.15,.20,.45,.20)
 fun choose(hz:DoubleArray,previousHz:Double):Int{
  require(hz.size==prior.size)
  var best=-1;var bestScore=Double.NEGATIVE_INFINITY
  for(i in hz.indices){
   val f=hz[i];if(!f.isFinite()||f !in 75.0..850.0)continue
   var support=0.0
   for(j in hz.indices)if(hz[j].isFinite()&&hz[j]>0&&abs(1200*log2(hz[j]/f))<25)support+=prior[j]
   val continuity=if(previousHz.isFinite()&&previousHz>0).18*exp(-abs(12*log2(f/previousHz))/2.0)else 0.0
   val score=support+continuity
   if(score>bestScore+1e-9){bestScore=score;best=i}
  }
  return best
 }
}
