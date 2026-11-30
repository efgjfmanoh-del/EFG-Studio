package com.efg.studio
import kotlin.math.*
/** Streaming detector on the worker, not Oboe callback. Input PCM16-scale Float. */
internal class LivePitchTracker(private val hopSamples:Int=200,private val quietVoice:Boolean=false) {
 init{require(hopSamples in 1..400)}
 data class Reading(val hz:Double,val confidence:Double,val midi:Double,val cents:Double,val inputFrame:Long,val elapsedMs:Double)
 private val ring=DoubleArray(400);private val window=DoubleArray(400)
 private val precision=if(quietVoice)YinPitchDetector()else null
 var stablePitch:Boolean=false
  set(value){if(field!=value){field=value;precision?.reset()}}
 private var index=0;private var available=0;private var hop=0;private var group=0;private var sum=0.0;private var frames=0L
 var reading:Reading?=null;private set
 var analyses=0L;private set
 fun reset(){precision?.reset();index=0;available=0;hop=0;group=0;sum=0.0;frames=0;reading=null;analyses=0}
 fun push(input:FloatArray,n:Int){
  require(n in 0..input.size)
  for(i in 0 until n){
   val sample=input[i];if(!sample.isFinite()){reset();continue}
   frames++;sum+=sample/32768.0
   if(++group<6)continue
   ring[index]=sum/6;index=(index+1)%400;group=0;sum=0.0
   if(available<400){available++;if(available<400)continue}else if(++hop<hopSamples)continue
   hop=0
   for(j in 0 until 400)window[j]=ring[(index+j)%400]
   // Raise only the detector's analysis copy, never the audio. Preserve the silence floor.
   if(quietVoice){val mean=window.average();val rms=sqrt(window.sumOf{(it-mean)*(it-mean)}/window.size);if(rms>=.0007&&rms<.02){val g=.02/rms;for(j in window.indices)window[j]=(window[j]-mean)*g}}
   val start=System.nanoTime();val yin=precision?.estimate(window,stablePitch)
   // Strong YIN candidates drive Tune; retain the existing native detector when YIN is uncertain.
   val p=if(yin!=null)yin else VocalPitch.estimate(window)
   val elapsed=(System.nanoTime()-start)/1e6;analyses++
   reading=if(p!=null&&p.first in 75.0..850.0&&p.second>=.78){
    val midi=69+12*log2(p.first/440)
    Reading(p.first,p.second,midi,100*(midi-midi.roundToInt()),frames-1200,elapsed)
   }else null
  }
 }
}
