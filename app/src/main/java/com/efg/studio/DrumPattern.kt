package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Original synthesized one-bar percussion pattern, 16 steps, offline PCM. */
object DrumPattern{
 val names=listOf("Kick","Snare","Hi-hat","Clap")
 const val STEPS=16
 fun frames(bpm:Int,bars:Int)=((Wav.RATE*240.0/bpm.coerceIn(20,300))*bars.coerceIn(1,8)).roundToInt()
 fun startFrame(stepIndex:Int,bpm:Int,swing:Float):Int{
  val step=Wav.RATE*15.0/bpm.coerceIn(20,300)
  return ((stepIndex+if(stepIndex%2==1)swing.coerceIn(0f,.45f).toDouble() else 0.0)*step).roundToInt()
 }
 fun render(pattern:List<List<Boolean>>,bpm:Int,bars:Int,dst:File,swing:Float=0f,velocity:List<Int> = List(4){100}){
  require(pattern.size==4&&pattern.all{it.size==STEPS})
  require(pattern.any{it.any{v->v}}){"Ative pelo menos um passo."}
  val tempo=bpm.coerceIn(20,300);val repeats=bars.coerceIn(1,8);val total=frames(tempo,repeats)
  require(swing.isFinite()&&velocity.size==4&&velocity.all{it in 1..127})
  val voices=Array(4){v->
   val n=(Wav.RATE*listOf(.22,.16,.075,.13)[v]).roundToInt()
   var seed=7193+v*97;var previous=0.0
   FloatArray(n){i->
    val t=i.toDouble()/Wav.RATE;seed=seed*1664525+1013904223
    val noise=seed.toDouble()/Int.MAX_VALUE;val high=(noise-previous)*.5;previous=noise
    val attack=min(1.0,i/48.0)
    val sound=when(v){
     0->sin(2*PI*(48*t+65*.035*(1-exp(-t/.035))))*exp(-t*22)*.67
     1->(noise*.75+sin(2*PI*175*t)*.25)*exp(-t*34)*.4
     2->high*exp(-t*80)*.27
     else->high*(exp(-t*55)+if(t>.012)exp(-(t-.012)*65)else 0.0)*.23
    }
    (sound*attack).toFloat()
   }
  }
  val pcm=FloatArray(total)
  for(b in 0 until repeats)for(s in 0 until STEPS)for(v in 0..3)if(pattern[v][s]){
   val start=startFrame(b*STEPS+s,tempo,swing)
   val voice=voices[v];for(i in 0 until min(voice.size,total-start))pcm[start+i]+=voice[i]*(velocity[v]/100f)
  }
  try{RandomAccessFile(dst,"rw").use{f->
   f.setLength(0);Wav.header(f,1,total);val raw=ByteArray(16384);var at=0
   while(at<total){val n=min(raw.size/2,total-at);for(i in 0 until n){
    val endFade=min(1f,(total-1-at-i)/240f)
    val v=(pcm[at+i]*endFade*26000).roundToInt().coerceIn(-32768,32767);raw[2*i]=v.toByte();raw[2*i+1]=(v shr 8).toByte()
   };f.write(raw,0,n*2);at+=n}
   f.fd.sync()
  }}catch(e:Exception){dst.delete();throw e}
 }
}
