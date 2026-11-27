package com.efg.studio
import kotlin.math.*

object FxAnalysis {
 const val N=2048
 data class Biquad(val b0:Double,val b1:Double,val b2:Double,val a1:Double,val a2:Double)
 fun bell(freq:Float,gain:Float,q:Float):Biquad{
  val w=2*PI*freq.coerceIn(20f,20000f)/48000.0
  val amp=10.0.pow(gain.coerceIn(-18f,18f)/40.0)
  val alpha=sin(w)/(2*q.coerceIn(.1f,12f))
  val a0=1+alpha/amp
  return Biquad((1+alpha*amp)/a0,-2*cos(w)/a0,(1-alpha*amp)/a0,-2*cos(w)/a0,(1-alpha/amp)/a0)
 }
 private data class C(val r:Double,val i:Double){
  operator fun plus(b:C)=C(r+b.r,i+b.i)
  operator fun minus(b:C)=C(r-b.r,i-b.i)
  operator fun times(b:C)=C(r*b.r-i*b.i,r*b.i+i*b.r)
  operator fun times(k:Double)=C(r*k,i*k)
  operator fun div(b:C):C{val d=b.r*b.r+b.i*b.i;return C((r*b.r+i*b.i)/d,(i*b.r-r*b.i)/d)}
  fun db()=20*log10(sqrt(r*r+i*i).coerceAtLeast(1e-9))
 }
 fun response(s:Inserts.Slot,hz:Double):Double{
  if(!s.enabled)return 0.0
  val w=2*PI*hz/48000;val z=C(cos(w),-sin(w));val one=C(1.0,0.0)
  fun low(h:Double):C{val p=exp(-2*PI*h/48000);return C(1-p,0.0)/(one-z*p)}
  fun gain(v:Float)=10.0.pow(v/20.0)
  return when(s.kind){
   Inserts.Kind.MULTI_EQ->MultiEq.response(s.bands,hz)
   Inserts.Kind.PARAMETRIC->{val b=bell(s.a,s.b,s.c);((C(b.b0,0.0)+z*b.b1+z*z*b.b2)/(one+z*b.a1+z*z*b.a2)).db()}
   Inserts.Kind.FILTER->{val p=exp(-2*PI*s.a.coerceIn(20f,500f)/48000);((one-z)*p/(one-z*p)).db()}
   Inserts.Kind.EQ->{val l=low(250.0);val h=low(3000.0);(l*gain(s.a)+(h-l)*gain(s.b)+(one-h)*gain(s.c)).db()}
   else->0.0
  }
 }
 fun spectrum(pcm:FloatArray):FloatArray{
  require(pcm.size==N)
  val re=DoubleArray(N){i->pcm[i]/32768.0*(.5-.5*cos(2*PI*i/(N-1)))}
  val im=DoubleArray(N)
  var j=0
  for(i in 1 until N){var bit=N/2;while(j and bit!=0){j=j xor bit;bit=bit shr 1};j=j xor bit
   if(i<j){val v=re[i];re[i]=re[j];re[j]=v}}
  var len=2
  while(len<=N){val angle=-2*PI/len
   for(base in 0 until N step len){for(k in 0 until len/2){val p=base+k;val q=p+len/2;val c=cos(angle*k);val s=sin(angle*k)
    val tr=re[q]*c-im[q]*s;val ti=re[q]*s+im[q]*c;re[q]=re[p]-tr;im[q]=im[p]-ti;re[p]+=tr;im[p]+=ti}}
   len*=2
  }
  return FloatArray(N/2){i->(20*log10((sqrt(re[i]*re[i]+im[i]*im[i])*4/N).coerceAtLeast(1e-6))).toFloat().coerceIn(-120f,12f)}
 }
}
