package com.efg.studio
import kotlin.math.*
/** One musical target per insert, two native shifters preserve stereo channels. */
object TuneInsert{
 data class Reading(val inputHz:Double,val inputMidi:Double,val targetMidi:Int,val correctionCents:Double,val confidence:Double)
 enum class Character(val label:String,val amount:Float,val speed:Float){NATURAL("Natural",.70f,60f),MELODIC("Melódico",.95f,15f),HARD("Hard Tune",1f,0f)}
 fun character(s:Inserts.Slot,mode:Character)=s.copy(mix=mode.amount,attack=mode.speed,blend=1f)
 fun settings(s:Inserts.Slot)=TuneCorrection.Settings(s.a.toInt().coerceIn(0,11),TuneCorrection.Scale.entries[s.b.toInt().coerceIn(0,2)],s.mix.coerceIn(0f,1f),s.attack.coerceIn(0f,250f),s.extra>=.5f)
 fun resolve(s:Inserts.Slot,key:String):Inserts.Slot{if(s.kind!=Inserts.Kind.TUNE||s.c<.5f)return s;val k=TuneCorrection.fromKey(key);return s.copy(a=k.root.toFloat(),b=k.scale.ordinal.toFloat())}
 fun slots(slots:List<Inserts.Slot>,key:String)=slots.map{resolve(it,key)}
 fun rack(rack:MixRack.State,key:String)=rack.copy(channels=rack.channels.map{it.copy(inserts=slots(it.inserts,key))})
 internal class Processor:AutoCloseable{
  private val pitch=LivePitchTracker(hopSamples=80,quietVoice=true);private val target=LiveTuneTarget()
  var reading:Reading?=null;private set
  private val a=LiveTuneShift();private val b=LiveTuneShift()
  private var mid=FloatArray(256);private var lout=FloatArray(256);private var rout=FloatArray(256)
  fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int){
   if(n>mid.size){mid=FloatArray(n);lout=FloatArray(n);rout=FloatArray(n)}
   val set=settings(s);for(i in 0 until n)mid[i]=(l[i]+r[i])*.5f
   pitch.push(mid,n);val p=pitch.reading;val note=target.update(p,set)
   val semi=if(p==null||note==null)0.0 else (note-p.midi).coerceIn(-2.0,2.0)*set.amount
   reading=if(p==null||note==null)null else Reading(p.hz,p.midi,note,semi*100,p.confidence)
   a.process(l,lout,n,p?.hz,semi,set.speedMs,set.preserveFormants);b.process(r,rout,n,p?.hz,semi,set.speedMs,set.preserveFormants)
   lout.copyInto(l,0,0,n);rout.copyInto(r,0,0,n)
  }
  override fun close(){a.close();b.close()}
 }
}
