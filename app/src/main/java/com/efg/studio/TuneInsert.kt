package com.efg.studio
import kotlin.math.*
/** One musical target per insert, two native shifters preserve stereo channels. */
object TuneInsert{
 data class Reading(val inputHz:Double,val inputMidi:Double,val targetMidi:Int,val correctionCents:Double,val confidence:Double)
 enum class Character(val label:String,val amount:Float,val speed:Float){NATURAL("Natural",.70f,60f),MELODIC("Melódico",.95f,15f),HARD("Hard Tune",1f,0f)}
 fun character(s:Inserts.Slot,mode:Character)=s.copy(mix=mode.amount,attack=mode.speed,blend=1f,tuneHumanize=0f,tuneExpression=0f)
 fun settings(s:Inserts.Slot)=TuneCorrection.Settings(s.a.toInt().coerceIn(0,11),TuneCorrection.Scale.entries[s.b.toInt().coerceIn(0,2)],s.mix.coerceIn(0f,1f),s.attack.coerceIn(0f,250f),s.extra>=.5f,s.tuneExcluded and 4095)
 fun toggleNote(s:Inserts.Slot,effective:Inserts.Slot,pitchClass:Int):Inserts.Slot{val set=settings(effective);val step=Math.floorMod(pitchClass-set.root,12);if(step !in set.scale.steps)return s;val bit=1 shl step;val next=s.tuneExcluded xor bit;if(set.scale.steps.none{(next and (1 shl it))==0})return s;return s.copy(tuneExcluded=next)}
 fun correction(error:Double,amount:Float,expression:Float):Double{val x=(1.0-abs(error)/1.5).coerceIn(0.0,1.0);return error.coerceIn(-2.0,2.0)*amount.coerceIn(0f,1f)*(1-expression.coerceIn(0f,1f)*(1-x))}
 fun response(base:Float,humanize:Float,heldFrames:Long):Float=base+(humanize.coerceIn(0f,1f)*100f*((heldFrames-7200)/14400f).coerceIn(0f,1f))
 fun resolve(s:Inserts.Slot,key:String):Inserts.Slot{if(s.kind!=Inserts.Kind.TUNE||s.c<.5f)return s;val k=TuneCorrection.fromKey(key);return s.copy(a=k.root.toFloat(),b=k.scale.ordinal.toFloat())}
 fun slots(slots:List<Inserts.Slot>,key:String)=slots.map{resolve(it,key)}
 fun rack(rack:MixRack.State,key:String)=rack.copy(channels=rack.channels.map{it.copy(inserts=slots(it.inserts,key))})
 internal class Processor:AutoCloseable{
  private val pitch=LivePitchTracker(hopSamples=80,quietVoice=true);private val target=LiveTuneTarget()
  var reading:Reading?=null;private set
  private val a=LiveTuneShift();private val b=LiveTuneShift()
  private var heldNote:Int?=null;private var heldFrames=0L
  private var mid=FloatArray(256);private var lout=FloatArray(256);private var rout=FloatArray(256)
  fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int){
   if(n>mid.size){mid=FloatArray(n);lout=FloatArray(n);rout=FloatArray(n)}
   val set=settings(s);for(i in 0 until n)mid[i]=(l[i]+r[i])*.5f
   pitch.stablePitch=set.speedMs>15f
   pitch.push(mid,n);val p=pitch.reading;val note=target.update(p,set)
   if(note==null||note!=heldNote){heldNote=note;heldFrames=0}else heldFrames+=n
   val semi=if(p==null||note==null)0.0 else correction(note-p.midi,set.amount,s.tuneExpression)
   val response=response(set.speedMs,s.tuneHumanize,heldFrames)
   reading=if(p==null||note==null)null else Reading(p.hz,p.midi,note,semi*100,p.confidence)
   a.process(l,lout,n,p?.hz,semi,response,set.preserveFormants);b.process(r,rout,n,p?.hz,semi,response,set.preserveFormants)
   lout.copyInto(l,0,0,n);rout.copyInto(r,0,0,n)
  }
  override fun close(){a.close();b.close()}
 }
}
