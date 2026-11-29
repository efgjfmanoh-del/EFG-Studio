package com.efg.studio
import kotlin.math.*

/** Three causal, stereo-linked analog-inspired topologies. No circuit-accuracy claim. */
object AnalogCompressor {
 fun gainReduction(level:Float,threshold:Float,ratio:Float,knee:Float):Float {
  val over=level-threshold;val r=ratio.coerceAtLeast(1f)
  val k=knee.coerceAtLeast(0f)
  return if(k<=.01f)max(0f,over)*(1-1/r) else when{over<=-k/2->0f;over>=k/2->over*(1-1/r);else->(1-1/r)*(over+k/2).pow(2)/(2*k)}
 }
 internal class Processor(private val kind:Inserts.Kind){
  private var power=0f;private var gain=0f;private var memory=0f
  var reduction=0f;private set
  internal fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int,detectorL:FloatArray?,detectorR:FloatArray?,align:AlignmentDelay,prefixLatency:Int){
   val fet=kind==Inserts.Kind.FET;val mu=kind==Inserts.Kind.VARIMU
   val drive=if(fet)FxSuite.db(s.a.coerceIn(-12f,24f))else 1f
   val threshold=if(fet)-20f else s.a.coerceIn(-48f,0f)
   val ratio=if(mu)2f else s.b.coerceIn(1f,20f)
   val makeup=FxSuite.db((if(mu)s.b else s.c).coerceIn(-12f,18f))
   val wet=s.mix.coerceIn(0f,1f)
   val attack=FxSuite.smoothing(if(fet)s.attack.coerceIn(.02f,1f)else s.attack.coerceIn(.1f,100f))
   val release=FxSuite.smoothing(s.release.coerceIn(10f,1500f))
   val detector=FxSuite.smoothing(if(mu)25f else 8f)
   val slow=FxSuite.smoothing(600f)
   val delay=if(detectorL!=null||detectorR!=null)prefixLatency else 0;align.configure(delay)
   for(i in 0 until n){
    if(delay>0)align.push(detectorL?.get(i)?:0f,detectorR?.get(i)?:0f)
    val dl=(if(detectorL==null)l[i]else if(delay>0)align.left else detectorL[i])*drive/32768f
    val dr=(if(detectorR==null)r[i]else if(delay>0)align.right else detectorR[i])*drive/32768f
    val peak=max(abs(dl),abs(dr));power=detector*power+(1-detector)*peak*peak
    val db=20f*log10((if(fet)peak else sqrt(power)).coerceAtLeast(.000001f))
    val effective=if(mu)(1.4f+max(0f,db-threshold)/12f).coerceIn(1.4f,6f)else ratio
    val target=gainReduction(db,threshold,effective,if(fet)0f else if(mu)12f else s.extra.coerceIn(0f,12f)).coerceIn(0f,40f)
    val pole=if(target>gain)attack else release;gain=pole*gain+(1-pole)*target
    memory=slow*memory+(1-slow)*gain
    reduction=if(mu)max(gain,memory*.75f)else gain
    val g=FxSuite.db(-reduction)*makeup*drive
    val x=l[i];val y=r[i]
    val a=x*g/32768f;val b=y*g/32768f
    val outA=if(mu)AnalogColor.sample(a,1.15f,3)else if(fet)AnalogColor.sample(a,1.08f,4)else a
    val outB=if(mu)AnalogColor.sample(b,1.15f,3)else if(fet)AnalogColor.sample(b,1.08f,4)else b
    l[i]=x*(1-wet)+outA*32768f*wet;r[i]=y*(1-wet)+outB*32768f*wet
   }
  }
 }
}
