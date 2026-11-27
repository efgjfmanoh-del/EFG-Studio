package com.efg.studio
/** Signed manual placement offset; does not modify the dry recording. */
object TakeTiming {
 fun correctedStart(start:Int,frames:Int,offsetMs:Int):Int {
  require(frames in 1..Wav.MAX_FRAMES)
  return (start.toLong()-offsetMs.coerceIn(-500,500)*48L).coerceIn(0L,(Wav.MAX_FRAMES-frames).toLong()).toInt()
 }
}
