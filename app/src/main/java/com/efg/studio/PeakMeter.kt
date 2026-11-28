package com.efg.studio
import kotlin.math.*

/** Sample peak in PCM16 units. Float stages may exceed full scale without hard clipping. */
object PeakMeter {
 data class Reading(val left:Float=0f,val right:Float=0f,val held:Float=0f,val alarm:Boolean=false){
  val peak get()=max(left,right)
 }
 data class Frame(val tracks:Map<String,Reading> = emptyMap(),val master:Reading?=null,val input:Reading?=null,val output:Reading?=null,val rack:List<Reading> = emptyList())
 fun db(amplitude:Float):Float=if(amplitude<=0f)Float.NEGATIVE_INFINITY else 20f*log10(amplitude)
 fun label(amplitude:Float):String=if(amplitude<=0f)"−∞" else String.format(java.util.Locale.ROOT,"%+.1f",db(amplitude))
 fun fraction(amplitude:Float)=((db(amplitude)+60f)/60f).coerceIn(0f,1f)
 fun segmentCount(amplitude:Float,total:Int):Int {require(total>0);return (fraction(amplitude)*total).let{floor(it).toInt().coerceIn(0,total)}}
 /** All samples included across publication windows. No allocations in add(). */
 class Accumulator(private val rawInput:Boolean=false,private val floatStage:Boolean=false){
  private var l=0f;private var r=0f;private var maxPeak=0f;private var alarm=false
  fun add(left:Float,right:Float){
   l=max(l,abs(left));r=max(r,abs(right))
   maxPeak=max(maxPeak,max(l,r))
   if(rawInput){if(left>=32767f||left<=-32768f||right>=32767f||right<=-32768f)alarm=true}
   else if(floatStage){if(abs(left)>32768f||abs(right)>32768f)alarm=true}
   else if(left>32767f||left< -32768f||right>32767f||right< -32768f)alarm=true
  }
  fun read():Reading{
   val v=Reading(l/32768f,r/32768f,maxPeak/32768f,alarm)
   l=0f;r=0f;return v
  }
 }
}
