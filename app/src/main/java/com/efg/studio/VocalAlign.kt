package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

object VocalAlign {
 const val HOP=240 // 5 ms
 data class Match(val lagFrames:Int,val score:Double)
 fun envelope(file:File,trimIn:Int,trimOut:Int):DoubleArray{
  val info=Wav.info(file);val n=min(Wav.clipLength(info.frames,trimIn,trimOut)/HOP,1600)
  return RandomAccessFile(file,"r").use{f->f.seek(info.offset+trimIn.toLong()*info.channels*2);val raw=ByteArray(HOP*info.channels*2)
   DoubleArray(n){f.readFully(raw);var sum=0.0;for(k in raw.indices step 2){val x=((raw[k].toInt() and 255) or (raw[k+1].toInt() shl 8)).toShort()/32768.0;sum+=x*x};sqrt(sum/(raw.size/2))}
  }
 }
 fun match(reference:DoubleArray,candidate:DoubleArray):Match?{
  if(min(reference.size,candidate.size)<100)return null
  fun diff(a:DoubleArray)=DoubleArray(a.size-1){i->ln(1+a[i+1]*30)-ln(1+a[i]*30)}
  val a=diff(reference);val b=diff(candidate)
  val scores=(-40..40).map{lag->
   val begin=max(0,-lag);val end=min(a.size,b.size-lag);var cross=0.0;var aa=0.0;var bb=0.0
   for(i in begin until end){val x=a[i];val y=b[i+lag];cross+=x*y;aa+=x*x;bb+=y*y}
   lag to if(aa>1e-4&&bb>1e-4)cross/sqrt(aa*bb)else 0.0
  }
  val best=scores.maxByOrNull{it.second}?:return null
  val rival=scores.filter{abs(it.first-best.first)>2}.maxOfOrNull{it.second}?:0.0
  return if(best.second>=.65&&best.second-rival>=.08)Match(best.first*HOP,best.second)else null
 }
}
