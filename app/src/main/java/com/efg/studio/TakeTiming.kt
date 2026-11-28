package com.efg.studio
/** Signed manual placement offset; does not modify the dry recording. */
object TakeTiming {
 /** A zero-valued calibration is valid; an explicit project override always wins. */
 fun fixedCalibration(savedMs:Int?,currentMs:Int,manualOverride:Boolean)=!manualOverride&&savedMs!=null&&savedMs==currentMs
 /** First captured frame relative to playback origin. Timestamp clocks must share MONOTONIC. */
 fun timestampOffset(inputFrame:Long,inputNs:Long,outputFrame:Long,outputNs:Long,firstSavedInputFrame:Long):Int?{
  if(inputFrame<0||outputFrame<0||firstSavedInputFrame<0||inputNs<=0||outputNs<=0)return null
  val difference=(inputNs-outputNs).toDouble()*Wav.RATE/1e9-inputFrame+firstSavedInputFrame+outputFrame
  return difference.takeIf{it.isFinite()&&kotlin.math.abs(it)<=Wav.RATE/2}?.let{kotlin.math.round(it).toInt()}
 }
 fun stableOffset(values:List<Int>):Int?{
  if(values.size<3)return null
  val sorted=values.sorted()
  if(sorted.last()-sorted.first()>Wav.RATE/100)return null
  return sorted[sorted.size/2]
 }
 data class Placement(val start:Int,val trimIn:Int)
 fun placement(start:Int,frames:Int,manualMs:Int,measured:Int?):Placement{
  require(frames in 1..Wav.MAX_FRAMES)
  val shift=if(measured==null||manualMs!=0)-manualMs.coerceIn(-500,500)*48L else measured.toLong()
  val raw=start.toLong()+shift
  val trim=if(raw<=-frames.toLong())0 else (-raw).coerceIn(0L,(frames-1).toLong()).toInt()
  return Placement(raw.coerceIn(0L,(Wav.MAX_FRAMES-frames+trim).toLong()).toInt(),trim)
 }
 fun correctedStart(start:Int,frames:Int,offsetMs:Int):Int {
  require(frames in 1..Wav.MAX_FRAMES)
  return (start.toLong()-offsetMs.coerceIn(-500,500)*48L).coerceIn(0L,(Wav.MAX_FRAMES-frames).toLong()).toInt()
 }
}
