package com.efg.studio

import kotlin.math.*

/** Mono/stereo 48 kHz K-weighted programme loudness (BS.1770 gating).
 * True peak is a 4x windowed-sinc estimate, not certified against EBU test vectors. */
internal class OfflineLoudness(private val channels:Int){
 init{require(channels in 1..2)}
 private class Filter(val b0:Double,val b1:Double,val b2:Double,val a1:Double,val a2:Double){
  private var z1=0.0;private var z2=0.0
  fun step(x:Double):Double{val y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y}
 }
 private val pre=Array(channels){Filter(1.53512485958697,-2.69169618940638,1.19839281085285,-1.69065929318241,0.73248077421585)}
 private val high=Array(channels){Filter(1.0,-2.0,1.0,-1.99004745483398,0.99007225036621)}
 private val segment=DoubleArray(4);private var segmentIndex=0;private var segments=0;private var frames=0;private var energy=0.0
 private val blocks=ArrayList<Double>()
 private val history=Array(channels){DoubleArray(12)}
 private var cursor=0;private var peak=0.0
 private val coeff=Array(3){phase->DoubleArray(12){k->
  val x=k-5.0-(phase+1)/4.0
  val sinc=if(abs(x)<1e-12)1.0 else sin(PI*x)/(PI*x)
  sinc*(0.5+0.5*cos(PI*x/6.0))
 }.also{a->val total=a.sum();for(i in a.indices)a[i]/=total}}
 fun sample(channel:Int,v:Double){
  val y=high[channel].step(pre[channel].step(v));energy+=y*y
  history[channel][cursor]=v;peak=max(peak,abs(v))
  interpolated(channel)
 }
 private fun interpolated(channel:Int){
  for(p in coeff.indices){var v=0.0;for(k in 0..11)v+=history[channel][(cursor+1+k)%12]*coeff[p][k];peak=max(peak,abs(v))}
 }
 fun frame(){
  cursor=(cursor+1)%12;frames++
  if(frames==4800){segment[segmentIndex]=energy/4800;segmentIndex=(segmentIndex+1)%4;segments++;frames=0;energy=0.0;if(segments>=4)blocks.add(segment.sum()/4)}
 }
 fun integrated():Double?{
  val absGate=10.0.pow((-70.0+0.691)/10.0)
  val above=blocks.filter{it>absGate}
  if(above.isEmpty())return null
  val gate=max(absGate,above.average()/10.0)
  val accepted=above.filter{it>gate}
  return if(accepted.isEmpty())null else -0.691+10*log10(accepted.average())
 }
 fun truePeakEstimate():Double?{
  // Flush interpolation tail, not the loudness filter or programme duration.
  repeat(12){for(c in 0 until channels){history[c][cursor]=0.0;interpolated(c)};cursor=(cursor+1)%12}
  return if(peak>0.0)20*log10(peak)else null
 }
}
