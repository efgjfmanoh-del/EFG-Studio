package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Signed PCM envelope. No normalization, synthesized peaks or modification of audio. */
object Waveform {
 const val BIN_FRAMES=128
 data class Envelope(val frames:Int,val low:ShortArray,val high:ShortArray){
  init{require(frames>0&&low.size==(frames+BIN_FRAMES-1)/BIN_FRAMES&&high.size==low.size)}
  // Each level stores extrema of pairs from the previous level. Exact range queries are O(log bins).
  private val levels:List<Pair<ShortArray,ShortArray>> by lazy{
   val out=mutableListOf(low to high);var l=low;var h=high
   while(l.size>1){val n=(l.size+1)/2;val a=ShortArray(n);val b=ShortArray(n);for(i in 0 until n){val j=i*2;val k=min(j+1,l.lastIndex);a[i]=minOf(l[j],l[k]);b[i]=maxOf(h[j],h[k])};out.add(a to b);l=a;h=b};out
  }
  fun bounds(from:Int,to:Int):Pair<Float,Float>{
   val a=from.coerceIn(0,frames-1)/BIN_FRAMES
   val b=(to.coerceIn(from.coerceIn(0,frames-1)+1,frames)-1)/BIN_FRAMES
   var lo=32767;var hi=-32768
   var i=a
   while(i<=b){var level=0;while(level+1<levels.size&&i%(1 shl (level+1))==0&&(1 shl (level+1))<=b-i+1)level++
    val (l,h)=levels[level];val at=i shr level;lo=min(lo,l[at].toInt());hi=max(hi,h[at].toInt());i+=1 shl level
   }
   return lo/32768f to hi/32768f
  }
 }
 fun read(file:File):Envelope{
  val meta=Wav.info(file);val bins=(meta.frames+BIN_FRAMES-1)/BIN_FRAMES
  val low=ShortArray(bins);val high=ShortArray(bins)
  RandomAccessFile(file,"r").use{f->
   f.seek(meta.offset)
   val bytes=ByteArray(32768*meta.frameBytes)
   var offset=0
   while(offset<meta.frames){
    if(Thread.currentThread().isInterrupted)throw java.io.InterruptedIOException()
    val frames=min(32768,meta.frames-offset)
    f.readFully(bytes,0,frames*meta.frameBytes)
    var pos=0
    for(j in 0 until frames step BIN_FRAMES){
     val count=min(BIN_FRAMES,frames-j);var lo=32767;var hi=-32768
     repeat(count*meta.channels){val v=PcmSamples.read(bytes,pos,meta.bits).roundToInt().coerceIn(-32768,32767);pos+=meta.sampleBytes;lo=min(lo,v);hi=max(hi,v)}
     val bin=(offset+j)/BIN_FRAMES;low[bin]=lo.toShort();high[bin]=hi.toShort()
    }
    offset+=frames
   }
  }
  return Envelope(meta.frames,low,high).also{it.bounds(0,meta.frames)}
 }
 /** Screen-column envelope, bounded by the visible portion of the trimmed clip. */
 fun viewport(data:Envelope,trimIn:Int,trimOut:Int,clipX:Float,clipWidth:Float,viewWidth:Int):Columns?{
  val length=data.frames-trimIn-trimOut
  if(length<=0||clipWidth<=0f||viewWidth<=0||!clipX.isFinite()||!clipWidth.isFinite())return null
  val left=max(0f,clipX);val right=min(viewWidth.toFloat(),clipX+clipWidth)
  if(right<=left)return null
  val count=max(1,ceil(right-left).toInt());val low=FloatArray(count+1);val high=FloatArray(count+1)
  fun source(x:Float)=trimIn+(x-clipX).toDouble()/clipWidth*length
  for(i in 0..count){
   val x=left+(right-left)*i/count
   val next=left+(right-left)*min(i+1,count)/count
   val from=floor(source(x)).toInt().coerceIn(trimIn,trimIn+length-1)
   val to=ceil(source(next)).toInt().coerceIn(from+1,trimIn+length)
   val (lo,hi)=data.bounds(from,to);low[i]=lo;high[i]=hi
  }
  return Columns(left,right,low,high)
 }
 data class Columns(val left:Float,val right:Float,val low:FloatArray,val high:FloatArray)
}
