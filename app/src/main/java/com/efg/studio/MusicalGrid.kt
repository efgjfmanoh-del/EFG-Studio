package com.efg.studio
import kotlin.math.*

/** Shared musical grid and monitoring click. Constant tempo, 4/4, zero beat offset. */
object MusicalGrid{
 enum class Snap(val label:String,val divisions:Int){OFF("Livre",0),BAR("Compasso", -4),BEAT("Tempo",1),EIGHTH("1/8",2),SIXTEENTH("1/16",4);
  companion object{fun parse(value:String)=entries.firstOrNull{it.name==value}?:OFF}
 }
 data class Tick(val ms:Double,val beat:Long,val bar:Boolean)
 fun beatFrames(bpm:Int)=48000.0*60/bpm.coerceIn(20,300)
 fun snapFrame(frame:Int,bpm:Int,mode:Snap):Int{
  if(mode==Snap.OFF)return frame
  val step=beatFrames(bpm)*if(mode.divisions<0)4.0 else 1.0/mode.divisions
  return ((frame/step).roundToLong()*step).roundToInt()
 }
 fun ticks(window:Int,span:Int,bpm:Int):List<Tick>{
  val beatMs=beatFrames(bpm)/48
  val stride=if(span/beatMs>40)4 else 1
  val first=(ceil(window/beatMs/stride).toLong()*stride).coerceAtLeast(0)
  val last=floor((window.toLong()+span)/beatMs).toLong()
  if(first>last)return emptyList()
  return (first..last step stride.toLong()).map{Tick(it*beatMs,it,it%4==0L)}
 }
 /** Click mixed only in live output, never in takes or rendered WAV. */
 class Click(bpm:Int){
  private val period=beatFrames(bpm)
  private val accent=tone(1600.0,1800.0)
  private val normal=tone(1050.0,1200.0)
  private fun tone(hz:Double,peak:Double)=IntArray(720){i->
   val t=i/48000.0
   (sin(2*PI*hz*t)*peak*min(1.0,i/24.0)*exp(-i/145.0)).roundToInt()
  }
  fun mix(pcm:ShortArray,frames:Int,start:Int){
   require(frames>=0&&frames<=pcm.size/2&&start>=0)
   var beat=floor(start/period).toLong()
   var onset=(beat*period).roundToLong()
   for(i in 0 until frames){
    val frame=start.toLong()+i
    while(frame>=((beat+1)*period).roundToLong()){beat++;onset=(beat*period).roundToLong()}
    val offset=frame-onset
    if(offset in 0 until normal.size.toLong()){
     val click=if(beat%4==0L)accent[offset.toInt()]else normal[offset.toInt()]
     for(ch in 0..1){val j=i*2+ch;val original=pcm[j].toInt();val mixed=original+click
      pcm[j]=mixed.coerceIn(-32768,32767).toShort()}
    }
   }
  }
 }
}
