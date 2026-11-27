package com.efg.studio

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.*
import androidx.compose.ui.unit.dp

val LocalKnobHaptics=staticCompositionLocalOf{true}
object AnalogKnobMath {
 const val TICKS=30
 fun fraction(value:Float,min:Float,max:Float,logarithmic:Boolean=false):Float {
  if(max<=min)return 0f
  val v=value.coerceIn(min,max)
  return if(logarithmic&&min>0f)(ln(v/min)/ln(max/min)).coerceIn(0f,1f) else ((v-min)/(max-min)).coerceIn(0f,1f)
 }
 fun value(fraction:Float,min:Float,max:Float,logarithmic:Boolean=false):Float{
  val f=fraction.coerceIn(0f,1f)
  return if(logarithmic&&min>0f)(min*exp(ln(max/min)*f)).coerceIn(min,max) else min+(max-min)*f
 }
 fun detent(fraction:Float)=(fraction.coerceIn(0f,1f)*TICKS).toInt()
}
/** Real procedural control artwork; neutral machined face, colored calibrated ring. */
fun DrawScope.drawAnalogKnob(fraction:Float,accent:Color,enabled:Boolean,centered:Boolean=false){
 val f=fraction.coerceIn(0f,1f);val mid=Offset(size.width/2,size.height/2);val r=size.minDimension*.5f
 val bright=accent.copy(alpha=if(enabled)1f else .38f)
 fun polar(radius:Float,degrees:Float):Offset{val a=degrees*PI/180;return Offset(mid.x+cos(a).toFloat()*radius,mid.y+sin(a).toFloat()*radius)}
 val ring=r*.83f
 drawCircle(Color(0xFF090D10),r*.72f,mid)
 drawCircle(Brush.radialGradient(listOf(Color(0xFF485056),Color(0xFF2E3439),Color(0xFF181D21)),center=mid-Offset(r*.17f,r*.22f),radius=r*.95f),r*.64f,mid)
 drawCircle(Color(0xFF778087),r*.64f,mid,style=Stroke(1.dp.toPx()))
 val angle=135f+270f*f
 for(i in 0 until 24){
  val t=i*15f+angle
  drawLine(if(i%2==0)Color(0xFF656D72)else Color(0xFF202529),polar(r*.53f,t),polar(r*.63f,t),1.dp.toPx(),StrokeCap.Round)
 }
 for(i in 0..AnalogKnobMath.TICKS){
  val a=135f+270f*i/AnalogKnobMath.TICKS
  val active=if(centered)i.toFloat()/AnalogKnobMath.TICKS in min(.5f,f)..max(.5f,f) else i.toFloat()/AnalogKnobMath.TICKS<=f
  drawLine(if(active)bright else Color(0xFF687077).copy(alpha=.7f),polar(r*(if(i%5==0).77f else .82f),a),polar(r*.96f,a),(if(i%5==0)1.8.dp else 1.dp).toPx(),StrokeCap.Round)
 }
 val start=if(centered)135f+270f*min(.5f,f)else 135f
 val sweep=if(centered)270f*abs(f-.5f)else 270f*f
 if(sweep>0f)drawArc(bright.copy(alpha=.24f),start,sweep,false,Offset(mid.x-ring,mid.y-ring),Size(ring*2,ring*2),style=Stroke(5.dp.toPx(),cap=StrokeCap.Round))
 drawLine(Color(0xFFE9EDF0),polar(r*.17f,angle),polar(r*.49f,angle),2.4.dp.toPx(),StrokeCap.Round)
}
