package com.efg.studio
import android.media.*
import java.io.*
import java.nio.ByteOrder
import kotlin.math.*

/** Local-only Android decoder. PCM16 stereo/mono, bounded streaming conversion. */
object AudioImport {
 fun decode(source:File,dest:File){
  val raw=File(dest.parentFile,dest.name+".pcm")
  val extractor=MediaExtractor();var decoder:MediaCodec?=null
  try {
   extractor.setDataSource(source.absolutePath)
   val track=(0 until extractor.trackCount).firstOrNull{extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true}?:error("Áudio não reconhecido")
   val format=extractor.getTrackFormat(track)
   val mime=format.getString(MediaFormat.KEY_MIME)?:error("Formato inválido")
   extractor.selectTrack(track)
   val codec=MediaCodec.createDecoderByType(mime);decoder=codec
   codec.configure(format,null,null,0);codec.start()
   var rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE);var channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
   var inputDone=false;var outputDone=false;var stalled=0;var bytes=0L
   val info=MediaCodec.BufferInfo()
   raw.outputStream().buffered().use{out->
    while(!outputDone){
     var advanced=false
     if(!inputDone){val i=codec.dequeueInputBuffer(10000)
      if(i>=0){val buffer=codec.getInputBuffer(i)?:error("Buffer");buffer.clear();val n=extractor.readSampleData(buffer,0)
       if(n<0){codec.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true}
       else{codec.queueInputBuffer(i,0,n,extractor.sampleTime.coerceAtLeast(0),0);extractor.advance()};advanced=true
      }
     }
     val o=codec.dequeueOutputBuffer(info,10000)
     if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
      val f=codec.outputFormat;val newRate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);val newCh=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
      require(bytes==0L||(newRate==rate&&newCh==channels)){"Formato variável não suportado"}
      rate=newRate;channels=newCh
      require(channels in 1..2&&rate in 8000..192000)
      require(!f.containsKey(MediaFormat.KEY_PCM_ENCODING)||f.getInteger(MediaFormat.KEY_PCM_ENCODING)==AudioFormat.ENCODING_PCM_16BIT){"PCM incompatível"}
      advanced=true
     }else if(o>=0){
      try{if(info.size>0&&info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0){
       val b=codec.getOutputBuffer(o)?:error("Buffer");b.position(info.offset);b.limit(info.offset+info.size)
       val chunk=ByteArray(minOf(65536,info.size));while(b.hasRemaining()){val n=minOf(chunk.size,b.remaining());b.get(chunk,0,n);bytes+=n;require(bytes<=rate.toLong()*channels*2*Wav.MAX_SECONDS){"Limite de 60 minutos"};if(bytes/1048576!=(bytes-n)/1048576)require(raw.parentFile!!.usableSpace>=Wav.STORAGE_RESERVE+n){"Espaço insuficiente na decodificação"};out.write(chunk,0,n)}
      };outputDone=info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0}
      finally{codec.releaseOutputBuffer(o,false)}
      advanced=true
     }
     stalled=if(advanced)0 else stalled+1;check(stalled<1500){"Decodificador não respondeu"}
    }
   }
   require(channels in 1..2&&rate in 8000..192000&&bytes>0&&bytes%(channels*2)==0L)
   val frames=bytes/(channels*2);val outputFrames=(frames*Wav.RATE/rate).toInt()
   require(outputFrames in 1..Wav.MAX_FRAMES)
   require(dest.parentFile!!.usableSpace>=outputFrames.toLong()*channels*2+Wav.STORAGE_RESERVE){"Espaço insuficiente para WAV"}
   RandomAccessFile(dest,"rw").use{f->f.setLength(0);Wav.header(f,channels,outputFrames)}
   raw.inputStream().buffered().use{input->FileOutputStream(dest,true).buffered().use{out->
    fun readFrame(target:IntArray){for(c in 0 until channels){val a=input.read();val b=input.read();if(a<0||b<0)throw EOFException();target[c]=(a or (b shl 8)).toShort().toInt()}}
    var prev=IntArray(channels);var next=IntArray(channels);readFrame(prev);if(frames>1)readFrame(next)else prev.copyInto(next);var index=0L
    for(i in 0 until outputFrames){val pos=i.toLong()*rate.toDouble()/Wav.RATE;val target=floor(pos).toLong().coerceAtMost(frames-1)
     while(index<target){val swap=prev;prev=next;next=swap;index++;if(index+1<frames)readFrame(next)else prev.copyInto(next)}
     val frac=(pos-target).coerceIn(0.0,1.0)
     for(c in 0 until channels){val v=(prev[c]+(next[c]-prev[c])*frac).roundToInt().coerceIn(-32768,32767);out.write(v and 255);out.write((v shr 8) and 255)}
    }
   }}
   Wav.info(dest)
  }finally{try{decoder?.stop()}catch(_:Exception){};decoder?.release();extractor.release();raw.delete()}
 }
}
