package com.efg.studio

import java.io.*
import kotlin.math.*

/** Strict PCM16 48kHz reader, bounded to 10 minutes per track. */
object Wav {
 const val RATE = 48000
 const val MAX_FRAMES = RATE * 600
 data class Info(val channels:Int,val offset:Long,val frames:Int)
 private fun RandomAccessFile.ascii(n:Int):String = ByteArray(n).also { readFully(it) }.toString(Charsets.US_ASCII)
 private fun RandomAccessFile.u16():Int = readUnsignedByte() or (readUnsignedByte() shl 8)
 private fun RandomAccessFile.u32():Long = u16().toLong() or (u16().toLong() shl 16)
 private fun RandomAccessFile.w16(v:Int) { write(v and 255); write((v ushr 8) and 255) }
 private fun RandomAccessFile.w32(v:Int) { w16(v); w16(v ushr 16) }
 fun header(f:RandomAccessFile,channels:Int,frames:Int) {
  val bytes=frames*channels*2
  f.seek(0); f.writeBytes("RIFF"); f.w32(36+bytes); f.writeBytes("WAVEfmt "); f.w32(16)
  f.w16(1); f.w16(channels); f.w32(RATE); f.w32(RATE*channels*2); f.w16(channels*2); f.w16(16)
  f.writeBytes("data"); f.w32(bytes)
 }
 fun info(file:File):Info = RandomAccessFile(file,"r").use { f ->
  require(f.ascii(4)=="RIFF") {"Arquivo não é WAV RIFF"}; f.u32(); require(f.ascii(4)=="WAVE")
  var channels=0; var offset=-1L; var bytes=0L
  while(f.filePointer+8<=f.length()) {
   val tag=f.ascii(4); val size=f.u32(); val start=f.filePointer
   require(size<=f.length()-start) {"WAV incompleto"}
   if(tag=="fmt ") {
    require(size>=16); require(f.u16()==1) {"Use WAV PCM 16 bits"}
    channels=f.u16(); require(channels in 1..2); require(f.u32()==RATE.toLong()) {"Use WAV 48 kHz"}
    f.u32(); require(f.u16()==channels*2); require(f.u16()==16)
   } else if(tag=="data") { offset=start; bytes=size }
   f.seek(start+size+(size and 1L))
  }
  require(channels in 1..2 && offset>=0 && bytes>0 && bytes%(channels*2)==0L)
  val frames=bytes/(channels*2); require(frames<=MAX_FRAMES) {"Limite: 10 minutos"}
  Info(channels,offset,frames.toInt())
 }
 data class Track(val file:File,val gain:Float,val pan:Float,val start:Int=0,val highPass:Boolean=false,val drive:Float=0f,val trimIn:Int=0,val trimOut:Int=0,val sidechain:Int=-1,val duck:Float=0f)
 fun peaks(file:File,bins:Int=96):List<Float> {
  val meta=info(file)
  return RandomAccessFile(file,"r").use { f ->
   List(bins){i->
    val from=i.toLong()*meta.frames/bins; val to=(i+1L)*meta.frames/bins
    val count=(to-from).coerceAtLeast(0)
    var peak=0
    if(count>0){f.seek(meta.offset+from*meta.channels*2)
     val buf=ByteArray((count*meta.channels*2).toInt());f.readFully(buf)
     for(k in buf.indices step 2){val v=((buf[k].toInt() and 255) or (buf[k+1].toInt() shl 8)).toShort().toInt();peak=max(peak,abs(v))}
    }
    peak/32768f
   }
  }
 }
 data class Master(val enabled:Boolean=false,val gainDb:Float=0f,val ceilingDb:Float=-1f)
 fun clipLength(frames:Int,trimIn:Int,trimOut:Int):Int {
  require(frames>0 && trimIn>=0 && trimOut>=0 && trimIn.toLong()+trimOut<frames)
  return frames-trimIn-trimOut
 }
 fun mix(tracks:List<Track>,out:File,master:Master=Master()) {
  require(tracks.isNotEmpty())
  val inputs=mutableListOf<RandomAccessFile>()
  try {
   val infos=tracks.map { info(it.file) }
   tracks.forEachIndexed { i,t -> inputs.add(RandomAccessFile(t.file,"r").apply { seek(infos[i].offset) }) }
   val lengths=tracks.indices.map { clipLength(infos[it].frames,tracks[it].trimIn,tracks[it].trimOut) }
   val frames=tracks.indices.maxOf { lengths[it]+tracks[it].start.coerceIn(0,MAX_FRAMES) }; require(frames<=MAX_FRAMES) { "Sessão excede 10 minutos" }
   val lastIn=Array(tracks.size){FloatArray(2)}; val lastOut=Array(tracks.size){FloatArray(2)}
   val env=FloatArray(tracks.size)
   val masterGain=10f.pow(master.gainDb.coerceIn(-12f,12f)/20f)
   val ceiling=32767f*10f.pow(master.ceilingDb.coerceIn(-6f,-.1f)/20f)
   val gains=tracks.map { t -> val p=t.pan.coerceIn(-1f,1f); val g=t.gain.coerceIn(0f,1f); Pair(g*min(1f,1-p),g*min(1f,1+p)) }
   RandomAccessFile(out,"rw").use { dest ->
    dest.setLength(0); header(dest,2,frames)
    val buffer=ByteArray(4096*4)
    var pos=0
    while(pos<frames) {
     val n=min(4096,frames-pos); val l=FloatArray(n); val r=FloatArray(n); val left=Array(tracks.size){FloatArray(n)}; val right=Array(tracks.size){FloatArray(n)}
     inputs.forEachIndexed { i,f ->
      val start=tracks[i].start.coerceIn(0,MAX_FRAMES)
      val begin=max(pos,start); val finish=min(pos+n,start+lengths[i])
      val count=(finish-begin).coerceAtLeast(0); val ch=infos[i].channels
      if(count==0)return@forEachIndexed
      f.seek(infos[i].offset+(begin-start+tracks[i].trimIn).toLong()*ch*2)
      val raw=ByteArray(count*ch*2); f.readFully(raw)
      fun sample(k:Int):Int = ((raw[k].toInt() and 255) or (raw[k+1].toInt() shl 8)).toShort().toInt()
      fun fx(v:Int,k:Int):Float {
       var x=v.toFloat()
       if(tracks[i].highPass){val y=.9896f*(lastOut[i][k]+x-lastIn[i][k]);lastIn[i][k]=x;lastOut[i][k]=y;x=y}
       val drive=tracks[i].drive.coerceIn(0f,1f)
       if(drive>0f){val amount=1f+drive*4f;x=(tanh((x/32768f*amount).toDouble())/tanh(amount.toDouble())*32767).toFloat()}
       return x
      }
      for(j in 0 until count) { val a=sample(j*ch*2); val b=if(ch==2)sample(j*ch*2+2) else a; val k=begin-pos+j;left[i][k]=fx(a,0)*gains[i].first; right[i][k]=fx(b,1)*gains[i].second }
     }
     for(j in 0 until n) {
      tracks.forEachIndexed { i,t ->
       val s=t.sidechain; var g=1f
       if(s in tracks.indices && s!=i && t.duck>0f){
        val detector=max(abs(left[s][j]),abs(right[s][j]))/32768f
        val coefficient=if(detector>env[i]) .9979f else .99986f
        env[i]=coefficient*env[i]+(1-coefficient)*detector
        val reduction=t.duck.coerceIn(0f,1f)*((env[i]-.035f)/.20f).coerceIn(0f,1f)*.85f
        g=1f-reduction
       }
       l[j]+=left[i][j]*g;r[j]+=right[i][j]*g
      }
      var lv=l[j];var rv=r[j]
      if(master.enabled){
       lv*=masterGain;rv*=masterGain
       val peak=max(abs(lv),abs(rv))
       val knee=ceiling*.55f
       val compressed=if(peak>knee)knee+(peak-knee)/3f else peak
       val g=if(peak>0f)min(1f,min(ceiling,compressed)/peak)else 1f
       lv*=g;rv*=g
      }
      val a=lv.roundToInt().coerceIn(-32768,32767); val b=rv.roundToInt().coerceIn(-32768,32767)
      buffer[j*4]=a.toByte(); buffer[j*4+1]=(a shr 8).toByte(); buffer[j*4+2]=b.toByte(); buffer[j*4+3]=(b shr 8).toByte() }
     dest.write(buffer,0,n*4); pos+=n
    }
   }
  } finally { inputs.forEach { it.close() } }
 }
}
