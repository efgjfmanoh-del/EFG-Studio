package com.efg.studio
import kotlin.math.*
object TimelineMath {
 const val ANCHOR=0f // The fixed playhead sits at the independent timeline viewport's left edge.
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
 fun followWindow(current:Int,cursor:Int,span:Int):Int{val width=span.coerceAtLeast(1);return if(cursor<current||cursor>=current+width)(cursor/width*width).coerceAtLeast(0)else current.coerceAtLeast(0)}
 /** Manual navigation changes only the viewport, never the transport. */
 fun browseWindow(origin:Int,delta:Float,width:Float,span:Int,duration:Int):Int=pan(origin,delta,width,span).coerceIn(0,(duration-span.coerceAtLeast(1)).coerceAtLeast(0))
 fun viewportForCursor(current:Int,cursor:Int,span:Int,duration:Int,following:Boolean):Int=(if(following)followWindow(current,cursor,span)else current).coerceIn(0,(duration-span.coerceAtLeast(1)).coerceAtLeast(0))
 fun playheadFraction(cursor:Int,window:Int,span:Int)=(cursor-window).toFloat()/span.coerceAtLeast(1)
 fun atX(x:Float,width:Float,window:Int,span:Int)=(window+x/width.coerceAtLeast(1f)*span).roundToInt().coerceIn(0,(Wav.MAX_MS-1))
 fun surfaceAnchorX(width:Float,header:Float,anchor:Float=ANCHOR):Float{
  val w=width.coerceAtLeast(0f);val left=header.coerceIn(0f,w)
  return left+(w-left)*anchor.coerceIn(0f,1f)
 }
 fun surfaceWidth(width:Float,header:Float)=(width-header.coerceIn(0f,width.coerceAtLeast(0f))).coerceAtLeast(1f)
 fun surfaceAtX(x:Float,width:Float,header:Float,window:Int,span:Int):Int{
  val usable=surfaceWidth(width,header)
  return atX((x-header.coerceIn(0f,width.coerceAtLeast(0f))).coerceIn(0f,usable),usable,window,span)
 }
 fun surfacePan(cursor:Int,delta:Float,width:Float,header:Float,span:Int)=pan(cursor,delta,surfaceWidth(width,header),span)
 /** Selected clip handles use density-independent distances passed in physical pixels.
  * Narrow clips remain movable instead of exposing overlapping trim targets. */
 fun clipDragMode(x:Float,left:Float,right:Float,edge:Float):Int{
  if(right<=left||edge<=0f||x<left-edge||x>right+edge)return -1
  if(right-left<=edge*2)return if(x in left..right)0 else -1
  return when{abs(x-left)<=edge->1;abs(x-right)<=edge->2;else->0}
 }
 fun pan(cursor:Int,delta:Float,width:Float,span:Int)=(cursor-delta/width.coerceAtLeast(1f)*span).roundToInt().coerceIn(0,(Wav.MAX_MS-1))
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
