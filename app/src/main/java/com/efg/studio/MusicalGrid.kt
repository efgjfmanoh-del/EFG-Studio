package com.efg.studio
import kotlin.math.*

/** Shared musical grid and monitoring click. Constant tempo, 4/4, zero beat offset. */
object MusicalGrid{
 enum class Snap(val label:String,val divisions:Int){OFF("Livre",0),BAR("Compasso", -4),BEAT("Tempo",1),EIGHTH("1/8",2),SIXTEENTH("1/16",4);
  companion object{fun parse(value:String)=entries.firstOrNull{it.name==value}?:OFF}
 }
 data class Tick(val ms:Double,val beat:Long,val bar:Boolean)
 fun beatFrames(bpm:Int)=beatFrames(bpm.toDouble())
 fun beatFrames(bpm:Double)=48000.0*60/(if(bpm.isFinite())bpm.coerceIn(20.0,300.0)else 120.0)
 fun snapFrame(frame:Int,bpm:Int,mode:Snap,exactBpm:Double=bpm.toDouble(),meter:Int=4,offsetSeconds:Double=0.0):Int{
  if(mode==Snap.OFF)return frame
  val step=beatFrames(exactBpm)*if(mode.divisions<0)meter.coerceIn(1,16).toDouble() else 1.0/mode.divisions
  val origin=offsetSeconds*48000
  if(frame<origin)return frame
  return (origin+((frame-origin)/step).roundToLong()*step).roundToInt()
 }
 fun ticks(window:Int,span:Int,bpm:Int,exactBpm:Double=bpm.toDouble(),meter:Int=4,offsetSeconds:Double=0.0):List<Tick>{
  val beatMs=beatFrames(exactBpm)/48;val count=meter.coerceIn(1,16);val origin=offsetSeconds*1000
  val stride=if(span/beatMs>40)count else 1
  val first=(ceil((window-origin)/beatMs/stride).toLong()*stride).coerceAtLeast(0)
  val last=floor((window.toLong()+span-origin)/beatMs).toLong()
  if(first>last)return emptyList()
  return (first..last step stride.toLong()).map{Tick(origin+it*beatMs,it,it%count==0L)}
 }
 /** Click mixed only in live output, never in takes or rendered WAV. */
 class Click(bpm:Int,exactBpm:Double=bpm.toDouble(),private val meter:Int=4,offsetSeconds:Double=0.0){
  private val period=beatFrames(exactBpm)
  private val origin=(offsetSeconds*48000).roundToLong()
  private val accent=tone(1600.0,1800.0)
  private val normal=tone(1050.0,1200.0)
  private fun tone(hz:Double,peak:Double)=IntArray(720){i->
   val t=i/48000.0
   (sin(2*PI*hz*t)*peak*min(1.0,i/24.0)*exp(-i/145.0)).roundToInt()
  }
  fun mixFloat(pcm:FloatArray,frames:Int,start:Int){
   require(frames>=0&&frames<=pcm.size/2&&start>=0)
   var beat=floor((start-origin)/period).toLong().coerceAtLeast(0)
   var onset=origin+(beat*period).roundToLong()
   for(i in 0 until frames){val frame=start.toLong()+i
    while(frame>=origin+((beat+1)*period).roundToLong()){beat++;onset=origin+(beat*period).roundToLong()}
    val offset=frame-onset
    if(offset in 0 until normal.size.toLong()){val value=if(beat%meter.coerceIn(1,16)==0L)accent[offset.toInt()]else normal[offset.toInt()];pcm[i*2]+=value;pcm[i*2+1]+=value}
   }
  }
  fun mix(pcm:ShortArray,frames:Int,start:Int){
   require(frames>=0&&frames<=pcm.size/2&&start>=0)
   var beat=floor((start-origin)/period).toLong().coerceAtLeast(0)
   var onset=origin+(beat*period).roundToLong()
   for(i in 0 until frames){
    val frame=start.toLong()+i
    while(frame>=origin+((beat+1)*period).roundToLong()){beat++;onset=origin+(beat*period).roundToLong()}
    val offset=frame-onset
    if(offset in 0 until normal.size.toLong()){
     val click=if(beat%meter.coerceIn(1,16)==0L)accent[offset.toInt()]else normal[offset.toInt()]
     for(ch in 0..1){val j=i*2+ch;val original=pcm[j].toInt();val mixed=original+click
      pcm[j]=mixed.coerceIn(-32768,32767).toShort()}
    }
   }
  }
 }
}
