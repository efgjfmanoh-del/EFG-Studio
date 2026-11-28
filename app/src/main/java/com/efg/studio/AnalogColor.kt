package com.efg.studio
import kotlin.math.*

/** Creative analog-inspired transfer curves, not circuit emulations. */
object AnalogColor {
 fun sample(x:Float,drive:Float,mode:Int):Float{
  val d=drive.coerceIn(1f,16f)
  val z=(x*d).coerceIn(-32f,32f)
  return when(mode){
   3->{val bias=.16f;val base=tanh(bias);(tanh(z+bias)-base)/(d*(1f-base*base))}
   4->z/(d*sqrt(1f+z*z))
   5->tanh(z*.85f)/(d*.85f)
   else->x
  }
 }
}
