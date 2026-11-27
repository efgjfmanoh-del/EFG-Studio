package com.efg.studio

import kotlin.math.*

/** Experimental, local-only monophonic pitch analysis and pitch-synchronous overlap-add.
 * Stable voiced regions only. Not a realtime vocal processor; unvoiced or unstable input bypasses. */
object Tune {
 enum class Scale(val steps:Set<Int>){
  CHROMATIC((0..11).toSet()), MAJOR(setOf(0,2,4,5,7,9,11)), MINOR(setOf(0,2,3,5,7,8,10))
 }
 data class Pitch(val hz:Double,val confidence:Double)
 private const val DOWNSAMPLE=4
 fun detect(pcm:FloatArray,offset:Int=0,rate:Int=48000):Pitch?{
  require(rate==48000)
  val count=min(8192,pcm.size-offset)
  if(offset<0||count<3072)return null
  val x=DoubleArray(count/DOWNSAMPLE){i->
   var v=0.0;for(k in 0 until DOWNSAMPLE)v+=pcm[offset+i*DOWNSAMPLE+k];v/DOWNSAMPLE
  }
  val sr=rate/DOWNSAMPLE
  val minLag=sr/1000;val maxLag=sr/65
  val window=min(768,x.size-maxLag)
  if(window<256)return null
  val mean=x.take(window).average()
  var power=0.0;for(i in 0 until window)power+=(x[i]-mean)*(x[i]-mean)
  if(sqrt(power/window)<.004)return null
  val d=DoubleArray(maxLag+1);var sum=0.0
  for(t in 1..maxLag){
   var v=0.0;for(i in 0 until window){val q=x[i]-x[i+t];v+=q*q}
   sum+=v;d[t]=if(sum>0)v*t/sum else 1.0
  }
  var best=-1;var t=minLag
  while(t<maxLag){if(d[t]<.15){while(t<maxLag&&d[t+1]<d[t])t++;best=t;break};t++}
  if(best<0)return null
  val a=d[best-1];val b=d[best];val c=d[min(best+1,maxLag)]
  val den=a-2*b+c;val adjust=if(abs(den)>1e-12)(.5*(a-c)/den).coerceIn(-.5,.5)else 0.0
  return Pitch(sr/(best+adjust),(1-b).coerceIn(0.0,1.0))
 }
 fun target(hz:Double,key:Int,scale:Scale):Double{
  require(hz>0&&hz.isFinite()&&key in 0..11)
  val midi=69+12*log2(hz/440.0)
  val center=midi.roundToInt()
  val note=(center-12..center+12).filter{Math.floorMod(it-key,12) in scale.steps}.minBy{abs(it-midi)}
  return 440.0*2.0.pow((note-69)/12.0)
 }
 fun correctStable(pcm:FloatArray,key:Int,scale:Scale,strength:Double=1.0):FloatArray{
  require(pcm.size<=480000){"Experimental: trecho até 10 segundos"}
  if(pcm.size<8192||strength<=0)return pcm.copyOf()
  val offsets=listOf(0,(pcm.size-8192)/2,pcm.size-8192)
  val pitches=offsets.map{detect(pcm,it)?:return pcm.copyOf()}
  val hz=pitches.map{it.hz}.average()
  if(pitches.any{it.confidence<.88||abs(it.hz-hz)/hz>.025})return pcm.copyOf()
  val ratio=(target(hz,key,scale)/hz).pow(strength.coerceIn(0.0,1.0))
  if(abs(ratio-1)<.001||ratio !in .75..1.33)return pcm.copyOf()
  val p=(48000/hz).roundToInt()
  val outPeriod=48000/(hz*ratio)
  fun peak(lo:Int,hi:Int):Int{
   var idx=lo.coerceIn(0,pcm.lastIndex)
   for(i in idx..hi.coerceIn(idx,pcm.lastIndex))if(pcm[i]>pcm[idx])idx=i
   return idx
  }
  val marks=ArrayList<Int>()
  marks.add(peak(p,2*p))
  while(marks.first()-p>0){val expected=marks.first()-p;val q=peak(expected-p/5,expected+p/5);if(q>=marks.first())break;marks.add(0,q)}
  while(marks.last()+p<pcm.size){
   val expected=marks.last()+p;val q=peak(expected-p/5,expected+p/5);if(q<=marks.last())break;marks.add(q)
  }
  if(marks.size<4)return pcm.copyOf()
  val out=FloatArray(pcm.size);val weight=FloatArray(pcm.size)
  var index=0;var center=marks.first().toDouble()
  while(center<pcm.size+p){
   val dst=center.roundToInt()
   while(index+1<marks.size&&abs(marks[index+1]-dst)<abs(marks[index]-dst))index++
   val src=marks[index]
   for(k in -p..p){
    val a=src+k;val b=dst+k
    if(a in pcm.indices&&b in pcm.indices){
     val win=(.5+.5*cos(PI*k/p)).toFloat()
     out[b]+=pcm[a]*win;weight[b]+=win
    }
   }
   center+=outPeriod
  }
  val fade=p*3
  return FloatArray(pcm.size){i->
   val blend=min(1f,min(i,pcm.lastIndex-i).toFloat()/fade).coerceIn(0f,1f)
   if(weight[i]<.1f)pcm[i]else (pcm[i]*(1-blend)+out[i]/weight[i]*blend).coerceIn(-1f,1f)
  }
 }
}
