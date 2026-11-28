package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Estimates recording placement using the same capture/playback loop as a normal take. */
object LoopbackCalibration{
 const val FRAMES=4*Wav.RATE
 const val MAX_OFFSET=24000
 private val starts=intArrayOf(Wav.RATE,2*Wav.RATE,3*Wav.RATE)
 private const val CHIPS=64
 private const val CHIP=8
 val pulse:ShortArray get(){
  var seed=123456789
  val signs=IntArray(CHIPS){seed=seed*1664525+1013904223;if(seed ushr 31==0)1 else -1}
  return ShortArray(CHIPS*CHIP){i->
   val edge=minOf(1.0,i/16.0,(CHIPS*CHIP-1-i)/16.0)
   (signs[i/CHIP]*1300*edge).roundToInt().toShort()
  }
 }
 data class Measurement(val offsets:List<Int>,val medianMs:Double,val spreadMs:Double,val minCorrelation:Double){
  val compensationMs get()=medianMs.roundToInt()
 }
 fun reference():ShortArray=ShortArray(FRAMES).also{pcm->val p=pulse;starts.forEach{p.copyInto(pcm,it)}}
 fun writeReference(file:File){
  val pcm=reference();val bytes=ByteArray(pcm.size*2)
  pcm.forEachIndexed{i,v->bytes[2*i]=v.toByte();bytes[2*i+1]=(v.toInt() shr 8).toByte()}
  RandomAccessFile(file,"rw").use{f->f.setLength(0);Wav.header(f,1,pcm.size);f.write(bytes)}
 }
 fun readMono(file:File):ShortArray{
  val info=Wav.info(file);require(info.channels==1&&info.frames==FRAMES){"Teste incompleto"}
  return RandomAccessFile(file,"r").use{f->f.seek(info.offset);val bytes=ByteArray(info.frames*info.sampleBytes);f.readFully(bytes);ShortArray(info.frames){i->PcmSamples.read(bytes,i*info.sampleBytes,info.bits).roundToInt().coerceIn(-32768,32767).toShort()}}
 }
 fun measure(pcm:ShortArray):Measurement{
  require(pcm.size==FRAMES){"Teste incompleto"}
  require(pcm.none{it.toInt()==32767||it.toInt()==-32768}){"Entrada saturada. Reduza o ganho."}
  val p=pulse
  fun score(at:Int,stride:Int):Double{
   var sx=0.0;var sy=0.0;var xx=0.0;var yy=0.0;var xy=0.0;var n=0
   for(j in p.indices step stride){val x=p[j].toDouble();val y=pcm[at+j].toDouble();sx+=x;sy+=y;xx+=x*x;yy+=y*y;xy+=x*y;n++}
   val vx=xx-sx*sx/n;val vy=yy-sy*sy/n
   if(vx<=0||vy/n<16.0)return 0.0
   return abs((xy-sx*sy/n)/sqrt(vx*vy)).coerceIn(0.0,1.0)
  }
  val offsets=mutableListOf<Int>();var minCorr=1.0
  for(start in starts){
   val from=start-MAX_OFFSET;val to=start+MAX_OFFSET
   var best=from;var bestScore=0.0
   for(i in from..to step 4){val s=score(i,4);if(s>bestScore){best=i;bestScore=s}}
   var exact=best;bestScore=0.0
   for(i in max(from,best-8)..min(to,best+8)){val s=score(i,1);if(s>bestScore){exact=i;bestScore=s}}
   require(bestScore>=.65){"Sinal de loopback não reconhecido. Confira o cabo, rota e ganho."}
   // Reject unrelated competing peaks outside 2 ms around the detected signal.
   var rival=0.0
   for(i in from..to step 4)if(abs(i-exact)>96)rival=max(rival,score(i,4))
   require(bestScore-rival>=.08){"Sinal ambíguo. Desative retornos e processamento externo."}
   offsets.add(exact-start);minCorr=min(minCorr,bestScore)
  }
  val sorted=offsets.sorted();val spread=(sorted.last()-sorted.first())/48.0
  require(spread<=5.0){"Medição instável (variação superior a 5 ms). Aumente o buffer e repita."}
  return Measurement(offsets,sorted[1]/48.0,spread,minCorr)
 }
}
