package com.efg.studio
import kotlin.math.*

/** Experimental causal, period-synchronous dual read-head shifter.
 * Monitor only. 1408-frame nominal delay; moving taps around that center.
 * No per-sample allocations; recording input remains untouched. */
internal class LiveTuneShift {
 companion object { const val DELAY=1408; private const val SIZE=4096 }
 private val ring=FloatArray(SIZE)
 private var written=0L
 private var phase=0.0
 private var shift=0.0
 private var period=240.0
 private var blend=0.0
 fun reset(){ring.fill(0f);written=0;phase=0.0;shift=0.0;period=240.0;blend=0.0}
 private fun read(delay:Double):Double{
  val p=written-delay
  if(p<0)return 0.0
  val i=floor(p).toLong();val frac=p-i
  val a=ring[(i and (SIZE-1).toLong()).toInt()]
  val b=ring[((i+1) and (SIZE-1).toLong()).toInt()]
  return a+(b-a)*frac
 }
 fun process(input:FloatArray,out:FloatArray,n:Int,hz:Double?,semitones:Double,speedMs:Float){
  require(n in 0..min(input.size,out.size))
  val voiced=hz!=null&&hz.isFinite()&&hz in 75.0..850.0&&semitones.isFinite()
  val goal=if(voiced)semitones.coerceIn(-2.0,2.0)else 0.0
  val targetPeriod=if(voiced)48000.0/hz!! else period
  val alpha=1-exp(-1/(48.0*speedMs.coerceIn(5f,250f)))
  for(i in 0 until n){
   val sample=input[i].takeIf{it.isFinite()}?:0f
   ring[(written and (SIZE-1).toLong()).toInt()]=sample
   period+=(targetPeriod-period)*.002
   shift+=(goal-shift)*alpha
   val wet=if(voiced&&abs(goal)>.005)1.0 else 0.0
   blend+=(wet-blend)*.003
   val span=2*period
   phase+=(1-2.0.pow(shift/12))/span;phase-=floor(phase)
   val other=(phase+.5)%1.0
   val w=.5-.5*cos(2*PI*phase)
   val a=read(DELAY+(phase-.5)*span)
   val b=read(DELAY+(other-.5)*span)
   val dry=read(DELAY.toDouble())
   out[i]=(dry+(a*w+b*(1-w)-dry)*blend).coerceIn(-32768.0,32767.0).toFloat()
   written++
  }
 }
}
