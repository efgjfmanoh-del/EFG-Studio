package com.efg.studio
import java.io.RandomAccessFile
import kotlin.math.roundToInt

/** Little-endian signed PCM. Float DSP units preserve all 24 integer bits without rescaling DSP thresholds. */
object PcmSamples {
 fun read(data:ByteArray,p:Int,bits:Int):Float {
  val lo=data[p].toInt() and 255
  return if(bits==24)(lo or ((data[p+1].toInt() and 255) shl 8) or (data[p+2].toInt() shl 16))/256f
  else (lo or (data[p+1].toInt() shl 8)).toShort().toFloat()
 }
 fun write(data:ByteArray,p:Int,value:Float,bits:Int){
  val v=if(bits==24)(value*256f).roundToInt().coerceIn(-8388608,8388607) else value.roundToInt().coerceIn(-32768,32767)
  data[p]=v.toByte();data[p+1]=(v shr 8).toByte();if(bits==24)data[p+2]=(v shr 16).toByte()
 }
 fun pad(file:RandomAccessFile,frames:Int,frameBytes:Int){
  val bytes=frames.toLong()*frameBytes
  file.setLength(44L+bytes+(bytes and 1L))
  if(bytes and 1L !=0L){file.seek(44L+bytes);file.write(0)}
 }
}
