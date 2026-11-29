package com.efg.studio
import kotlin.math.*

/** Optical-inspired, program-dependent stereo compressor; no lookahead or added latency.
 * The slow envelope models optical memory, not a circuit-level emulation. */
object OptoCompressor {
 internal class Processor {
  private var power=0f;private var fast=0f;private var slow=0f
  var reduction=0f;private set
  internal fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int,detectorL:FloatArray?=null,detectorR:FloatArray?=null,align:AlignmentDelay=AlignmentDelay(),prefixLatency:Int=0){
   val amount=s.a.coerceIn(0f,100f)/100f
   val threshold=-8f-46f*amount
   val ratio=if(s.c>=.5f)10f else 3f
   val makeup=10f.pow(s.b.coerceIn(-12f,24f)/20f)
   val wet=s.mix.coerceIn(0f,1f)
   val detector=exp(-1f/(48f*8f));val attack=exp(-1f/(48f*12f))
   val fastRelease=exp(-1f/(48f*80f));val slowAttack=exp(-1f/(48f*100f));val slowRelease=exp(-1f/(48f*700f))
   val delay=if(detectorL!=null||detectorR!=null)prefixLatency else 0
   align.configure(delay)
   for(i in 0 until n){
    if(delay>0)align.push(detectorL?.get(i)?:0f,detectorR?.get(i)?:0f)
    val a=(if(detectorL==null)l[i]else if(delay>0)align.left else detectorL[i])/32768f
    val b=(if(detectorR==null)r[i]else if(delay>0)align.right else detectorR[i])/32768f
    power=detector*power+(1-detector)*max(a*a,b*b)
    val above=10f*log10(power.coerceAtLeast(1e-12f))-threshold
    val knee=8f
    val gr=if(amount<=0f)0f else (when{above<=-knee/2->0f;above>=knee/2->above*(1-1/ratio);else->(1-1/ratio)*(above+knee/2).pow(2)/(2*knee)}).coerceIn(0f,30f)
    val f=if(gr>fast)attack else fastRelease;fast=f*fast+(1-f)*gr
    val p=if(gr>slow)slowAttack else slowRelease;slow=p*slow+(1-p)*gr
    reduction=if(amount<=0f)0f else max(fast,slow*.65f)
    val gain=1-wet+wet*10f.pow(-reduction/20f)*makeup
    l[i]*=gain;r[i]*=gain
   }
  }
 }
}
