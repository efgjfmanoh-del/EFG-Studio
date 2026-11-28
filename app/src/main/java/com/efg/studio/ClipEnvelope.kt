package com.efg.studio
import kotlin.math.min
/** Source-relative fades survive cuts and copies; the source WAV is never rewritten. */
data class ClipEnvelope(val inStart:Int=0,val inFrames:Int=0,val outEnd:Int=0,val outFrames:Int=0){
 fun gainAt(sourceFrame:Int):Float{
  val a=if(inFrames>0)((sourceFrame.toLong()-inStart).toFloat()/inFrames).coerceIn(0f,1f)else 1f
  val b=if(outFrames>0)((outEnd.toLong()-1-sourceFrame).toFloat()/outFrames).coerceIn(0f,1f)else 1f
  return min(a,b)
 }
 fun withIn(start:Int,length:Int,ms:Int)=copy(inStart=start,inFrames=(ms.coerceIn(0,10000)*48).coerceAtMost(length.coerceAtLeast(0)))
 fun withOut(end:Int,length:Int,ms:Int)=copy(outEnd=end,outFrames=(ms.coerceIn(0,10000)*48).coerceAtMost(length.coerceAtLeast(0)))
}
