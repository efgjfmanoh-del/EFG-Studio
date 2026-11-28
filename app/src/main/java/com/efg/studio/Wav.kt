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
 data class Track(val file:File,val gain:Float,val pan:Float,val start:Int=0,val highPass:Boolean=false,val drive:Float=0f,val trimIn:Int=0,val trimOut:Int=0,val sidechain:Int=-1,val duck:Float=0f,val inserts:List<Inserts.Slot>?=null,val id:String="",val clipGainDb:Float=0f,val envelope:ClipEnvelope=ClipEnvelope())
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
 fun mix(tracks:List<Track>,out:File,master:Master=Master(),rack:MixRack.State=MixRack.State()) {
  require(tracks.isNotEmpty())
  val files=mutableListOf<RandomAccessFile>()
  try{
   val infos=tracks.map{info(it.file)}
   tracks.forEach{files.add(RandomAccessFile(it.file,"r"))}
   val clipGains=tracks.map{ClipGain.linear(it.clipGainDb)}
   val lengths=tracks.indices.map{clipLength(infos[it].frames,tracks[it].trimIn,tracks[it].trimOut)}
   val baseFrames=tracks.indices.maxOf{tracks[it].start.coerceIn(0,MAX_FRAMES)+lengths[it]}
   require(baseFrames<=MAX_FRAMES){"Sessão excede 10 minutos"}
   val frames=(baseFrames+max(tracks.maxOfOrNull{FxSuite.tailFrames(it.inserts)}?:0,rack.tailFrames())).coerceAtMost(MAX_FRAMES)
   val ids=tracks.indices.map{tracks[it].id.ifBlank{it.toString()}};val block=256
   val engine=LiveDsp.Mixer(ids,block)
   val state=LiveDsp.Snapshot(tracks.mapIndexed{i,t->ids[i] to LiveDsp.Control(t.gain,t.pan,hp=t.highPass,drive=t.drive,source=ids.getOrNull(t.sidechain)?:"",duck=t.duck,inserts=t.inserts)}.toMap(),master,rack=rack)
   val left=Array(tracks.size){FloatArray(block)};val right=Array(tracks.size){FloatArray(block)}
   val raw=ByteArray(block*4);val output=ShortArray(block*2);val bytes=ByteArray(block*4)
   RandomAccessFile(out,"rw").use{dest->
    dest.setLength(0);header(dest,2,frames)
    var pos=0
    while(pos<frames){
     val n=min(block,frames-pos)
     tracks.forEachIndexed{i,t->
      left[i].fill(0f,0,n);right[i].fill(0f,0,n)
      val start=t.start.coerceIn(0,MAX_FRAMES);val begin=max(pos,start);val finish=min(pos+n,start+lengths[i]);val count=finish-begin
      if(count>0){
       val ch=infos[i].channels;val f=files[i];f.seek(infos[i].offset+(begin-start+t.trimIn).toLong()*ch*2);f.readFully(raw,0,count*ch*2)
       fun sample(k:Int)=((raw[k].toInt() and 255) or (raw[k+1].toInt() shl 8)).toShort().toFloat()
       for(j in 0 until count){val k=begin-pos+j;val p=j*ch*2;val g=clipGains[i]*t.envelope.gainAt(begin-start+t.trimIn+j);left[i][k]=sample(p)*g;right[i][k]=if(ch==2)sample(p+2)*g else left[i][k]}
      }
     }
     engine.render(left,right,n,state,-1,false,output)
     for(j in 0 until n*2){val v=output[j].toInt();bytes[j*2]=v.toByte();bytes[j*2+1]=(v shr 8).toByte()}
     dest.write(bytes,0,n*4);pos+=n
    }
   }
  }finally{files.forEach{it.close()}}
 }
}
