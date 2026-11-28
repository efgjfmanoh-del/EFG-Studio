package com.efg.studio
import kotlin.math.*
object TimelineMath {
 const val ANCHOR=.38f
 fun pinchZoom(current:Float,factor:Float):Float {
  if(!current.isFinite()||!factor.isFinite()||factor<=0f)return current.takeIf{it.isFinite()}?.coerceIn(1f,12f)?:1f
  return (current*factor).coerceIn(1f,12f)
 }
 fun keyLabel(key:String):String=when{
  key=="Não definida"||key.isBlank()->"—"
  key.endsWith(" menor")->key.removeSuffix(" menor")+"m"
  key.endsWith(" maior")->key.removeSuffix(" maior")
  else->key
 }
 fun window(cursor:Int,span:Int,anchor:Float=ANCHOR)=cursor-(span*anchor).roundToInt()
 fun atX(x:Float,width:Float,window:Int,span:Int)=(window+x/width.coerceAtLeast(1f)*span).roundToInt().coerceIn(0,599999)
 fun pan(cursor:Int,delta:Float,width:Float,span:Int)=(cursor-delta/width.coerceAtLeast(1f)*span).roundToInt().coerceIn(0,599999)
 data class TimeTick(val ms:Int,val major:Boolean)
 /** Absolute nonnegative ticks shared by ruler and lane grid. */
 fun timeTicks(window:Int,span:Int):List<TimeTick>{
  if(span<=0)return emptyList()
  val major=listOf(250,500,1000,2000,5000,10000,15000,30000,60000,120000,300000).firstOrNull{it>=span/4.0}?:300000
  val step=major/5
  val end=window.toLong()+span
  val first=((window.coerceAtLeast(0).toLong()+step-1)/step)*step
  if(end<first)return emptyList()
  return generateSequence(first){it+step}.takeWhile{it<=end&&it<=Int.MAX_VALUE}.map{TimeTick(it.toInt(),it%major==0L)}.toList()
 }
 fun contains(start:Int,length:Int,ms:Int)=ms*48>=start&&ms*48<start+length
 fun clock(ms:Int)=String.format(java.util.Locale.ROOT,"%02d:%02d.%03d",ms/60000,ms/1000%60,ms%1000)
 data class Split(val firstTrimOut:Int,val secondStart:Int,val secondTrimIn:Int)
 fun split(start:Int,frames:Int,trimIn:Int,trimOut:Int,cutAt:Int):Split?{
  val length=frames-trimIn-trimOut;val cut=cutAt-start
  if(length<=1||cut<=0||cut>=length)return null
  return Split(trimOut+length-cut,start+cut,trimIn+cut)
 }
}
