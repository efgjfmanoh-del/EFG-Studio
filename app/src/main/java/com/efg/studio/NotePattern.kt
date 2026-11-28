package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Local one-bar pitched step editor. Real PCM rendering; not a MIDI device or plugin host. */
object NotePattern {
 const val STEPS=16
 const val KEYS=12
 data class State(val notes:List<List<Int>> = List(KEYS){List(STEPS){0}},val octave:Int=4,val bars:Int=1,val swing:Float=0f,val instrument:Int=0){
  fun encode()=notes.flatten().joinToString(",")+";"+octave+";"+bars+";"+swing+";"+instrument
 }
 fun decode(raw:String?):State=runCatching{
  val a=raw.orEmpty().split(";");require(a.size==5)
  val n=a[0].split(",").map{it.toInt()};val o=a[1].toInt();val b=a[2].toInt();val s=a[3].toFloat();val instrument=a[4].toInt()
  require(n.size==KEYS*STEPS&&n.all{it in 0..127}&&o in 2..6&&b in 1..8&&s.isFinite()&&s in 0f.. .45f&&instrument in 0..2)
  State(n.chunked(STEPS),o,b,s,instrument)
 }.getOrElse{State()}
 fun hz(octave:Int,key:Int)=440.0*2.0.pow(((octave+1)*12+key-69)/12.0)
 fun render(s:State,bpm:Int,dest:File){
  require(s.notes.size==KEYS&&s.notes.all{it.size==STEPS&&it.all{v->v in 0..127}}&&s.notes.any{it.any{v->v>0}})
  require(s.octave in 2..6&&s.bars in 1..8&&s.swing.isFinite()&&s.swing in 0f.. .45f&&s.instrument in 0..2)
  val total=DrumPattern.frames(bpm,s.bars);val pcm=FloatArray(total);val length=(Wav.RATE*15.0/bpm.coerceIn(20,300)*.8).roundToInt()
  for(bar in 0 until s.bars)for(step in 0 until STEPS){
   val at=DrumPattern.startFrame(bar*STEPS+step,bpm,s.swing)
   val keys=(0 until KEYS).filter{s.notes[it][step]>0};if(keys.isEmpty())continue
   for(k in keys){
    val freq=hz(s.octave,k);val amp=.55*s.notes[k][step]/127.0/sqrt(keys.size.toDouble())
    for(i in 0 until min(length,total-at)){
     val t=i.toDouble()/Wav.RATE;val phase=2*PI*freq*t
     val env=min(1.0,i/240.0)*min(1.0,(length-i)/480.0)
     val wave=when(s.instrument){1->(sin(phase)+.25*sin(phase*2)+.12*sin(phase*3))/1.37;2->sin(phase)*exp(-t*8);else->sin(phase)}
     pcm[at+i]+=(wave*amp*env).toFloat()
    }
   }
  }
  try{RandomAccessFile(dest,"rw").use{f->
   f.setLength(0);Wav.header(f,1,total);val data=ByteArray(8192);var pos=0
   while(pos<total){val n=min(4096,total-pos);for(i in 0 until n){val v=(pcm[pos+i]*32767).roundToInt().coerceIn(-32768,32767);data[i*2]=v.toByte();data[i*2+1]=(v shr 8).toByte()};f.write(data,0,n*2);pos+=n};f.fd.sync()
  }}catch(e:Exception){dest.delete();throw e}
 }
}
