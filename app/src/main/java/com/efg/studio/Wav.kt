package com.efg.studio

import java.io.*
import kotlin.math.*

/** PCM16/24 48kHz reader, bounded to 60 minutes per track. DSP uses PCM16-scaled float units. */
object Wav {
 const val RATE = 48000
 const val MAX_SECONDS = 3600
 const val MAX_MS = MAX_SECONDS * 1000
 const val MAX_FRAMES = RATE * MAX_SECONDS
 const val STORAGE_RESERVE = 64L * 1024 * 1024
 const val MAX_IMPORT_BYTES = MAX_FRAMES * 6L + 1048576L
 data class Info(val channels:Int,val offset:Long,val frames:Int,val bits:Int=16){val sampleBytes get()=bits/8;val frameBytes get()=channels*sampleBytes}
 private fun RandomAccessFile.ascii(n:Int):String = ByteArray(n).also { readFully(it) }.toString(Charsets.US_ASCII)
 private fun RandomAccessFile.u16():Int = readUnsignedByte() or (readUnsignedByte() shl 8)
 private fun RandomAccessFile.u32():Long = u16().toLong() or (u16().toLong() shl 16)
 private fun RandomAccessFile.w16(v:Int) { write(v and 255); write((v ushr 8) and 255) }
 private fun RandomAccessFile.w32(v:Int) { w16(v); w16(v ushr 16) }
 fun header(f:RandomAccessFile,channels:Int,frames:Int,bits:Int=16) {
  require(bits==16||bits==24);require(channels in 1..2&&frames in 0..MAX_FRAMES)
  val frameBytes=channels*(bits/8);val bytes=frames*frameBytes
  f.seek(0); f.writeBytes("RIFF"); f.w32(36+bytes+(bytes and 1)); f.writeBytes("WAVEfmt "); f.w32(16)
  f.w16(1); f.w16(channels); f.w32(RATE); f.w32(RATE*frameBytes); f.w16(frameBytes); f.w16(bits)
  f.writeBytes("data"); f.w32(bytes)
 }
 fun info(file:File):Info = RandomAccessFile(file,"r").use { f ->
  require(f.ascii(4)=="RIFF") {"Arquivo não é WAV RIFF"}; f.u32(); require(f.ascii(4)=="WAVE")
  var channels=0; var bits=0; var offset=-1L; var bytes=0L
  while(f.filePointer+8<=f.length()) {
   val tag=f.ascii(4); val size=f.u32(); val start=f.filePointer
   require(size<=f.length()-start) {"WAV incompleto"}
   if(tag=="fmt ") {
    require(size>=16); require(f.u16()==1) {"Use WAV PCM 16 ou 24 bits"}
    channels=f.u16(); require(channels in 1..2); require(f.u32()==RATE.toLong()) {"Use WAV 48 kHz"}
    val byteRate=f.u32();val align=f.u16();bits=f.u16();require(bits==16||bits==24);require(align==channels*(bits/8)&&byteRate==RATE.toLong()*align)
   } else if(tag=="data") { offset=start; bytes=size }
   f.seek(start+size+(size and 1L))
  }
  require(channels in 1..2 && bits in listOf(16,24) && offset>=0 && bytes>0 && bytes%(channels*(bits/8))==0L)
  val frames=bytes/(channels*(bits/8)); require(frames<=MAX_FRAMES) {"Limite: 60 minutos"}
  Info(channels,offset,frames.toInt(),bits)
 }
 data class Track(val file:File,val gain:Float,val pan:Float,val start:Int=0,val highPass:Boolean=false,val drive:Float=0f,val trimIn:Int=0,val trimOut:Int=0,val sidechain:Int=-1,val duck:Float=0f,val inserts:List<Inserts.Slot>?=null,val id:String="",val clipGainDb:Float=0f,val envelope:ClipEnvelope=ClipEnvelope(),val trackId:String="")
 fun peaks(file:File,bins:Int=96):List<Float> {
  val meta=info(file)
  return RandomAccessFile(file,"r").use { f ->
   val buf=ByteArray(32768*meta.frameBytes)
   List(bins){i->
    val from=i.toLong()*meta.frames/bins; val to=(i+1L)*meta.frames/bins
    val count=(to-from).coerceAtLeast(0)
    var peak=0f
    if(count>0){f.seek(meta.offset+from*meta.frameBytes)
     var remaining=count
     while(remaining>0){val n=min(remaining,32768L).toInt();val bytes=n*meta.frameBytes;f.readFully(buf,0,bytes)
      for(k in 0 until bytes step meta.sampleBytes){val v=PcmSamples.read(buf,k,meta.bits);peak=max(peak,abs(v))};remaining-=n}
    }
    peak/32768f
   }
  }
 }
 data class Master(val enabled:Boolean=false,val gainDb:Float=0f,val ceilingDb:Float=-1f,val mode:MasterDynamics.Mode=MasterDynamics.Mode.LEGACY)
 fun clipLength(frames:Int,trimIn:Int,trimOut:Int):Int {
  require(frames>0 && trimIn>=0 && trimOut>=0 && trimIn.toLong()+trimOut<frames)
  return frames-trimIn-trimOut
 }
 interface StemSink {
  fun begin(frames:Int)
  fun block(position:Int,frames:Int,latency:Int,inputs:Array<FloatArray>)
 }
 fun mix(tracks:List<Track>,out:File,master:Master=Master(),rack:MixRack.State=MixRack.State(),format:RenderFormat=RenderFormat.PCM16,dither:Boolean=false,stemSink:StemSink?=null) {
  require(tracks.isNotEmpty()&&tracks.none{it.file.canonicalFile==out.canonicalFile})
  require(!dither||format!=RenderFormat.FLOAT32)
  val files=mutableListOf<RandomAccessFile>();var engine:LiveDsp.Mixer?=null
  try{
   val infos=tracks.map{info(it.file)}
   tracks.forEach{files.add(RandomAccessFile(it.file,"r"))}
   val clipGains=tracks.map{ClipGain.linear(it.clipGainDb)}
   val lengths=tracks.indices.map{clipLength(infos[it].frames,tracks[it].trimIn,tracks[it].trimOut)}
   val baseFrames=tracks.indices.maxOf{tracks[it].start.coerceIn(0,MAX_FRAMES)+lengths[it]}
   require(baseFrames<=MAX_FRAMES){"Sessão excede 60 minutos"}
   val frames=(baseFrames+max(tracks.maxOfOrNull{FxSuite.tailFrames(it.inserts)}?:0,rack.tailFrames())+rack.channels.sumOf{FxSuite.tuneTail(it.inserts)}).coerceAtMost(MAX_FRAMES)
   val ids=tracks.indices.map{tracks[it].id.ifBlank{it.toString()}};val block=256
   val mixer=LiveDsp.Mixer(ids,block);engine=mixer
   val state=LiveDsp.Snapshot(tracks.mapIndexed{i,t->ids[i] to LiveDsp.Control(t.gain,t.pan,hp=t.highPass,drive=t.drive,source=ids.getOrNull(t.sidechain)?:"",duck=t.duck,inserts=t.inserts,trackId=t.trackId)}.toMap(),master,rack=rack)
   mixer.prepare(state);val latency=mixer.nominalLatencyFrames
   val left=Array(tracks.size){FloatArray(block)};val right=Array(tracks.size){FloatArray(block)}
   val raw=ByteArray(block*6);val output=ShortArray(block*2);val floatOutput=FloatArray(block*2);val frameBytes=2*format.bytes;val bytes=ByteArray(block*frameBytes);val encoder=RenderEncoder(format,dither)
   val masterInputs=if(stemSink!=null)Array(MixRack.COUNT){FloatArray(block*2)}else null
   require((out.parentFile?:File(".")).usableSpace>=frames.toLong()*frameBytes+Wav.STORAGE_RESERVE){"Espaço insuficiente para renderizar"}
   stemSink?.begin(frames)
   RandomAccessFile(out,"rw").use{dest->
    dest.setLength(0);if(format==RenderFormat.FLOAT32){encoder.floatHeader(dest,frames)}else header(dest,2,frames,format.bytes*8)
    var pos=0
    while(pos<frames+latency){
     val n=min(block,frames+latency-pos)
     tracks.forEachIndexed{i,t->
      left[i].fill(0f,0,n);right[i].fill(0f,0,n)
      val start=t.start.coerceIn(0,MAX_FRAMES);val begin=max(pos,start);val finish=min(pos+n,start+lengths[i]);val count=finish-begin
      if(count>0){
       val info=infos[i];val ch=info.channels;val f=files[i];f.seek(info.offset+(begin-start+t.trimIn).toLong()*info.frameBytes);f.readFully(raw,0,count*info.frameBytes)
       fun sample(k:Int)=PcmSamples.read(raw,k,info.bits)
       for(j in 0 until count){val k=begin-pos+j;val p=j*info.frameBytes;val g=clipGains[i]*t.envelope.gainAt(begin-start+t.trimIn+j);left[i][k]=sample(p)*g;right[i][k]=if(ch==2)sample(p+info.sampleBytes)*g else left[i][k]}
      }
     }
     mixer.render(left,right,n,state,-1,false,output,floatOutput,masterInputs,pos)
     if(stemSink!=null&&masterInputs!=null)stemSink.block(pos,n,mixer.masterInputLatencyFrames,masterInputs)
     val skip=(latency-pos).coerceIn(0,n)
     for(j in skip*2 until n*2){encoder.write(bytes,j*format.bytes,floatOutput[j])}
     if(skip<n)dest.write(bytes,skip*frameBytes,(n-skip)*frameBytes);pos+=n
    }
   }
  }finally{engine?.close();files.forEach{it.close()}}
 }
}
