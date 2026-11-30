package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Offline monophonic pitch-synchronous overlap/add. No live path, no timeline shift. */
object TuneCorrection {
 const val MAX_CLIP_FRAMES=48000*60
 private const val HOP=1200
 private const val WINDOW=2400
 private const val EDGE=720
 val roots=listOf("C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B")
 enum class Scale(val label:String,val steps:Set<Int>){
  CHROMATIC("Cromática",(0..11).toSet()),MAJOR("Maior",setOf(0,2,4,5,7,9,11)),MINOR("Menor natural",setOf(0,2,3,5,7,8,10))
 }
 data class Settings(val root:Int=0,val scale:Scale=Scale.CHROMATIC,val amount:Float=.8f,val speedMs:Float=60f,val preserveFormants:Boolean=true,val excluded:Int=0)
 data class Result(val frames:Int,val voicedWindows:Int,val changedRegions:Int)
 fun fromKey(key:String):Settings{
  val k=key.trim().replace("♭","b").replace("♯","#")
  val names=listOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")
  val flats=mapOf("Db" to 1,"Eb" to 3,"Gb" to 6,"Ab" to 8,"Bb" to 10)
  val note=k.substringBefore(' ');val root=flats[note]?:names.indexOf(note)
  return if(root<0)Settings()else Settings(root,if(k.contains("menor",true)||k.contains("minor",true))Scale.MINOR else if(k.contains("maior",true)||k.contains("major",true))Scale.MAJOR else Scale.CHROMATIC)
 }
 fun activeSteps(s:Settings):Set<Int>{val active=s.scale.steps.filter{(s.excluded and (1 shl it))==0}.toSet();return active.ifEmpty{s.scale.steps}}
 fun targetMidi(midi:Double,s:Settings):Int{
  val center=midi.roundToInt()
  var best=center;var distance=Double.POSITIVE_INFINITY;val steps=activeSteps(s)
  for(note in center-12..center+12){if(Math.floorMod(note-s.root,12) !in steps)continue;val d=abs(note-midi);if(d<distance){distance=d;best=note}}
  return best
 }
 private const val FORMANT_N=2048
 private const val FORMANT_HOP=512
 /** Windowed native envelope delta, only inside corrected voiced regions.
  * Reuses PSOLA scratch buffers; no extra clip-sized allocations. */
 private fun preserveEnvelope(input:FloatArray,output:FloatArray,from:Int,to:Int,accum:FloatArray,weight:FloatArray){
  if(to-from<FORMANT_N)return
  accum.fill(0f);weight.fill(0f)
  val dry=FloatArray(FORMANT_N);val wet=FloatArray(FORMANT_N);val delta=FloatArray(FORMANT_N)
  val window=FloatArray(FORMANT_N){(.5-.5*cos(2*PI*it/(FORMANT_N-1))).toFloat()}
  for(start in from..(to-FORMANT_N) step FORMANT_HOP){
   input.copyInto(dry,0,start,start+FORMANT_N);output.copyInto(wet,0,start,start+FORMANT_N)
   val valid=NativeDsp.formantDelta(dry,wet,delta)
   val offset=start-from
   for(i in 0 until FORMANT_N){if(valid)accum[offset+i]+=delta[i];weight[offset+i]+=window[i]}
  }
  for(i in from until to){
   val k=i-from;val w=weight[k]
   if(w<.25f)continue
   val edge=min(1f,min(k,to-1-i)/EDGE.toFloat())*min(1f,w)
   val candidate=output[i]+accum[k]/w*edge
   // Do not introduce clipping into a previously safe sample.
   if(candidate.isFinite()&&abs(candidate)<=max(32767f,abs(output[i])))output[i]=candidate
  }
 }
 private data class F0(val hz:Double,val correction:Double)
 fun correct(input:FloatArray,s:Settings,manual:List<TuneGraph.Edit>?=null):Pair<FloatArray,Result>{
  require(manual==null||TuneGraph.valid(manual))
  require(input.size in 1..MAX_CLIP_FRAMES&&s.amount.isFinite()&&s.speedMs.isFinite())
  val out=input.copyOf()
  if(s.amount<=0f||input.size<WINDOW)return out to Result(input.size,0,0)
  val windows=(input.size-WINDOW)/HOP+1
  val f0=arrayOfNulls<F0>(windows)
  val decimated=DoubleArray(400)
  val region=IntArray(windows){-1};var editIndex=0;var lastEdit=-1
  var smooth=0.0;var prior=false;var voiced=0
  val alpha=exp(-25.0/s.speedMs.coerceIn(5f,250f))
  for(w in 0 until windows){
   val at=w*HOP
   if(manual!=null){
    val ms=(at+WINDOW/2)/48
    while(editIndex<manual.size&&manual[editIndex].note.lastMs<ms)editIndex++
    if(editIndex>=manual.size||ms<manual[editIndex].note.firstMs){prior=false;continue}
    if(editIndex!=lastEdit){prior=false;lastEdit=editIndex}
    region[w]=editIndex
   }
   for(i in 0 until 400){var sum=0.0;for(k in 0..5)sum+=input[at+i*6+k];decimated[i]=sum/(6*32768.0)}
   val estimate=VocalPitch.estimate(decimated)
   if(estimate==null||estimate.second<.78||estimate.first !in 75.0..850.0){prior=false;continue}
   val hz=estimate.first;val midi=69+12*log2(hz/440)
   val target=if(manual==null)targetMidi(midi,s)else manual[editIndex].target
   val desired=(target-midi).coerceIn(-2.0,2.0)*s.amount.coerceIn(0f,1f)
   smooth=if(prior)alpha*smooth+(1-alpha)*desired else desired
   f0[w]=F0(hz,smooth);prior=true;voiced++
  }
  fun at(frame:Double):F0{
   val w=((frame-WINDOW/2)/HOP).roundToInt().coerceIn(0,windows-1)
   return f0[w]?:error("Unvoiced region")
  }
  var first=0;var regions=0
  while(first<windows){
   if(f0[first]==null){first++;continue}
   var last=first
   while(last+1<windows&&f0[last+1]!=null&&region[last+1]==region[last]&&abs(log2(f0[last+1]!!.hz/f0[last]!!.hz))<.26)last++
   val from=first*HOP+WINDOW/2;val to=min(input.size,last*HOP+WINDOW/2+1)
   if(last-first>=2&&(first..last).any{abs(f0[it]!!.correction)>.035}){
    val accum=FloatArray(to-from);val weight=FloatArray(to-from)
    val marks=ArrayList<Int>()
    fun peak(center:Int,radius:Int):Int{
     val a=(center-radius).coerceIn(from,to-1);val b=(center+radius).coerceIn(a,to-1)
     var best=a;for(i in a..b)if(input[i]>input[best])best=i
     return best
    }
    var mark=peak(from+(48000/at(from.toDouble()).hz/2).roundToInt(),(48000/at(from.toDouble()).hz/2).roundToInt())
    while(mark<to-1){
     marks.add(mark)
     val period=48000/at(mark.toDouble()).hz
     val next=mark+period.roundToInt()
     if(next>=to)break
     mark=peak(next,(period*.18).roundToInt()).coerceAtLeast(mark+1)
    }
    if(marks.size>=3){
     var pos=marks.first().toDouble();var index=0
     while(pos<to){
      while(index+1<marks.size&&abs(marks[index+1]-pos)<abs(marks[index]-pos))index++
      val source=marks[index];val period=48000/at(source.toDouble()).hz
      val current=at(pos);val targetPeriod=48000/current.hz/2.0.pow(current.correction/12)
      val radius=ceil(max(period,targetPeriod)*1.15).toInt().coerceIn(48,900)
      val center=pos.roundToInt()
      for(d in -radius..radius){val dest=center+d;val src=source+d
       if(dest !in from until to||src !in input.indices)continue
       val w=(.5+.5*cos(PI*d/radius)).toFloat()
       accum[dest-from]+=input[src]*w;weight[dest-from]+=w
      }
      pos+=targetPeriod.coerceIn(50.0,700.0)
     }
     for(i in from until to){
      val k=i-from;val w=weight[k]
      if(w>.15f){val blend=min(1f,min(k,to-1-i)/EDGE.toFloat())*min(1f,w/.65f)
       out[i]=input[i]*(1-blend)+(accum[k]/w)*blend
      }
     }
     if(s.preserveFormants)preserveEnvelope(input,out,from,to,accum,weight)
     regions++
    }
   }
   first=last+1
  }
  return out to Result(input.size,voiced,regions)
 }
 fun render(source:File,dest:File,trimIn:Int,trimOut:Int,s:Settings,manual:List<TuneGraph.Edit>?=null):Result{
  require(source.canonicalFile!=dest.canonicalFile&&!dest.exists())
  val info=Wav.info(source);require(info.channels==1){"EFG Tune inicial: vocal mono"}
  val n=Wav.clipLength(info.frames,trimIn,trimOut);require(n<=MAX_CLIP_FRAMES){"Selecione um clipe vocal de até 60 segundos"}
  val raw=ByteArray(n*info.sampleBytes)
  RandomAccessFile(source,"r").use{f->f.seek(info.offset+trimIn.toLong()*info.frameBytes);f.readFully(raw)}
  val input=FloatArray(n){PcmSamples.read(raw,it*info.sampleBytes,info.bits)}
  val (output,result)=correct(input,s,manual)
  require(result.changedRegions>0){"Nenhuma região com correção tonal confiável; fonte preservada"}
  for(i in output.indices)PcmSamples.write(raw,i*info.sampleBytes,output[i],info.bits)
  try{
   source.copyTo(dest,overwrite=false)
   RandomAccessFile(dest,"rw").use{f->f.seek(info.offset+trimIn.toLong()*info.frameBytes);f.write(raw);f.fd.sync()}
   check(Wav.info(dest)==info)
  }catch(e:Exception){dest.delete();throw e}
  return result
 }
}
