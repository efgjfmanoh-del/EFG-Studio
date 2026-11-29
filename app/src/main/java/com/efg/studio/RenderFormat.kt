package com.efg.studio

import java.io.RandomAccessFile
import kotlin.math.roundToInt
import kotlin.random.Random

/** Export-only format. Original capture and internal PCM reader are unchanged. */
enum class RenderFormat(val bytes:Int,val label:String){
 PCM16(2,"PCM 16 bits"),PCM24(3,"PCM 24 bits"),FLOAT32(4,"IEEE Float32")
}

/** Quantize only after the shared mix graph. Independent TPDF per sample, optional. */
internal class RenderEncoder(private val format:RenderFormat,private val dither:Boolean,private val random:Random=Random.Default){
 init{require(!dither||format!=RenderFormat.FLOAT32)}
 fun write(data:ByteArray,p:Int,value:Float){
  require(value.isFinite()){"Amostra inválida durante exportação"}
  val v=when(format){
   RenderFormat.FLOAT32->(value/32768f).toRawBits()
   RenderFormat.PCM16->quantize(value.toDouble(),-32768,32767)
   RenderFormat.PCM24->quantize(value.toDouble()*256.0,-8388608,8388607)
  }
  for(i in 0 until format.bytes)data[p+i]=(v ushr (8*i)).toByte()
 }
 private fun quantize(value:Double,min:Int,max:Int):Int{
  val noise=if(dither)random.nextDouble()-random.nextDouble() else 0.0
  return (value+noise).coerceIn(min.toDouble(),max.toDouble()).roundToInt()
 }
 fun floatHeader(f:RandomAccessFile,frames:Int){
  require(format==RenderFormat.FLOAT32&&frames in 0..Wav.MAX_FRAMES)
  fun w16(v:Int){f.write(v and 255);f.write((v ushr 8) and 255)}
  fun w32(v:Int){w16(v);w16(v ushr 16)}
  val size=frames*8
  f.seek(0);f.writeBytes("RIFF");w32(50+size);f.writeBytes("WAVEfmt ");w32(18)
  w16(3);w16(2);w32(Wav.RATE);w32(Wav.RATE*8);w16(8);w16(32);w16(0)
  f.writeBytes("fact");w32(4);w32(frames);f.writeBytes("data");w32(size)
 }
}
