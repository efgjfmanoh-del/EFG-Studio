package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Bounded offline monophonic F0 estimates. Unvoiced frames have no note. */
object VocalPitch {
 data class Frame(val ms:Int,val hz:Double,val confidence:Double){val midi:Int get()=(69+12*log2(hz/440)).roundToInt()}
 data class Result(val frames:List<Frame>,val analyzedMs:Int,val windows:Int)
 private const val RATE=8000
 private const val WINDOW=400
 private const val HOP=200
 fun estimate(samples:DoubleArray):Pair<Double,Double>?{
  if(samples.size<WINDOW)return null
  val mean=samples.average();val x=DoubleArray(samples.size){samples[it]-mean}
  if(sqrt(x.sumOf{it*it}/x.size)<.005)return null
  val scores=DoubleArray(116)
  for(lag in 8..114){var cross=0.0;var e1=0.0;var e2=0.0
   for(i in 0 until x.size-lag){val a=x[i];val b=x[i+lag];cross+=a*b;e1+=a*a;e2+=b*b}
   scores[lag]=if(e1*e2>1e-12)cross/sqrt(e1*e2)else 0.0
  }
  val peak=(8..114).maxOf{scores[it]};if(peak<.7)return null
  val lag=(9..113).firstOrNull{scores[it]>=max(.7,peak*.92)&&scores[it]>=scores[it-1]&&scores[it]>=scores[it+1]}?:(8..114).maxByOrNull{scores[it]}?:return null
  val left=scores[lag-1];val center=scores[lag];val right=scores[lag+1];val den=left-2*center+right
  val offset=if(abs(den)>1e-8)(.5*(left-right)/den).coerceIn(-.5,.5)else 0.0
  return RATE/(lag+offset) to center.coerceIn(0.0,1.0)
 }
 fun note(midi:Int):String {val names=listOf("C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B");return names[Math.floorMod(midi,12)]+(Math.floorDiv(midi,12)-1)}
 fun analyze(file:File,trimIn:Int,trimOut:Int):Result{
  val info=Wav.info(file);val count=min(Wav.clipLength(info.frames,trimIn,trimOut),Wav.RATE*60);val n=count/6
  val data=DoubleArray(n);val ch=info.channels
  RandomAccessFile(file,"r").use{f->f.seek(info.offset+trimIn.toLong()*ch*info.sampleBytes);val raw=ByteArray(1024*6*ch*info.sampleBytes);var at=0
   while(at<n){val len=min(1024,n-at);f.readFully(raw,0,len*6*ch*info.sampleBytes)
    for(i in 0 until len){var sum=0.0;for(j in 0 until 6*ch){val k=(i*6*ch+j)*info.sampleBytes;sum+=PcmSamples.read(raw,k,info.bits)/32768.0};data[at+i]=sum/(6*ch)}
    at+=len
   }
  }
  val frames=ArrayList<Frame>();var windows=0
  for(at in 0..(n-WINDOW) step HOP){windows++;estimate(data.copyOfRange(at,at+WINDOW))?.let{(hz,c)->frames.add(Frame((at+WINDOW/2)*1000/RATE,hz,c))}}
  return Result(frames,count/48,windows)
 }
}
