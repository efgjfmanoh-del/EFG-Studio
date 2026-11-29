package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Local, bounded analysis. Estimates are applied only by explicit import policy or manual confirmation. */
object BeatIntelligence{
 data class Result(val bpm:Int?,val tempoScore:Float,val key:String?,val keyScore:Float,val exactBpm:Double?=bpm?.toDouble()){val alternatives:List<Double> get()=exactBpm?.let{listOf(it/2,it*2).filter{v->v in 20.0..300.0}}.orEmpty()}
 private val names=listOf("C","C♯","D","E♭","E","F","F♯","G","A♭","A","B♭","B")
 private val major=doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88)
 private val minor=doubleArrayOf(6.33,2.68,3.52,5.38,2.60,3.53,2.54,4.75,3.98,2.69,3.34,3.17)
 fun tempo(onsets:FloatArray,rate:Double=100.0):Pair<Int?,Float>{val v=tempoExact(onsets,rate);return v.first?.roundToInt() to v.second}
 fun tempoExact(onsets:FloatArray,rate:Double=100.0):Pair<Double?,Float>{
  require(rate.isFinite()&&rate>0)
  if(onsets.size<rate*4)return null to 0f
  val mean=onsets.average();val x=DoubleArray(onsets.size){(onsets[it]-mean).coerceAtLeast(0.0)}
  val power=x.sumOf{it*it};if(power<1e-8)return null to 0f
  fun score(lag:Int):Double{
   if(lag<=0||lag>=x.size)return 0.0
   var cross=0.0;var a=0.0;var b=0.0
   for(i in lag until x.size){cross+=x[i]*x[i-lag];a+=x[i]*x[i];b+=x[i-lag]*x[i-lag]}
   return cross/sqrt((a*b).coerceAtLeast(1e-20))
  }
  val lo=(rate*60/180).roundToInt();val hi=(rate*60/70).roundToInt()
  val best=(lo..hi).maxByOrNull{score(it)*.75+score(it*2)*.25}?:return null to 0f
  val s=score(best).toFloat()
  if(s<.18f)return null to s
  val prev=score(best-1);val mid=score(best);val next=score(best+1)
  val denom=prev-2*mid+next
  val delta=if(abs(denom)>1e-9)(.5*(prev-next)/denom).coerceIn(-.5,.5)else 0.0
  return (rate*60/(best+delta)).coerceIn(20.0,300.0) to s
 }
 fun key(chroma:DoubleArray):Pair<String?,Float>{
  require(chroma.size==12)
  val avg=chroma.average();val x=DoubleArray(12){chroma[it]-avg};val power=x.sumOf{it*it}
  if(power<1e-12)return null to 0f
  fun similarity(p:DoubleArray,root:Int):Double{
   val mean=p.average();var a=0.0;var b=0.0
   for(i in 0..11){val v=p[(i-root+12)%12]-mean;a+=v*x[i];b+=v*v}
   return a/sqrt(power*b)
  }
  val scores=(0..11).flatMap{r->listOf((names[r]+" maior") to similarity(major,r),(names[r]+" menor") to similarity(minor,r))}.sortedByDescending{it.second}
  val best=scores.first();val margin=(best.second-scores[1].second).toFloat()
  return (if(best.second>=.55&&margin>=.035f)best.first else null) to margin
 }
 fun analyze(file:File,trimIn:Int=0,trimOut:Int=0):Result{
  val info=Wav.info(file);val frames=Wav.clipLength(info.frames,trimIn,trimOut).coerceAtMost(Wav.RATE*60)
  val hop=480;val raw=ByteArray(hop*info.frameBytes);val onset=FloatArray(frames/hop)
  val chroma=DoubleArray(12);val n=4096;val window=DoubleArray(n){.5-.5*cos(2*PI*it/(n-1))}
  val block=DoubleArray(n);var fill=0;var chunks=0;var previous=0.0;var prior=0.0
  val coeff=DoubleArray(60){2*cos(2*PI*(440*2.0.pow((it+36-69)/12.0))/12000)}
  RandomAccessFile(file,"r").use{f->
   f.seek(info.offset+trimIn.toLong()*info.frameBytes)
   for(i in onset.indices){
    f.readFully(raw);var energy=0.0
    for(j in 0 until hop){
     var v=0.0
     for(ch in 0 until info.channels){val p=(j*info.channels+ch)*info.sampleBytes;v+=PcmSamples.read(raw,p,info.bits).toDouble()/32768}
     v/=info.channels;val high=v-prior;prior=v;energy+=high*high
     if(j%4==0){
      block[fill++]=v
      if(fill==n){
       if(chunks++%3==0){
        for(k in coeff.indices){var q1=0.0;var q2=0.0
         for(a in 0 until n){val q=block[a]*window[a]+coeff[k]*q1-q2;q2=q1;q1=q}
         val p=(q1*q1+q2*q2-coeff[k]*q1*q2).coerceAtLeast(0.0)
         chroma[k%12]+=sqrt(p)
        }
       }
       fill=0
      }
     }
    }
    val e=ln(1+energy*100);onset[i]=max(0.0,e-previous).toFloat();previous=e
   }
  }
  val tempo=tempoExact(onset);val key=key(chroma)
  return Result(tempo.first?.roundToInt(),tempo.second,key.first,key.second,tempo.first)
 }
}
