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
  if(samples.size!=WINDOW)return null
  val result=NativeDsp.estimatePitch(samples)?:return null
  return result[0] to result[1]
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
