package com.efg.studio
import kotlin.math.*

/** Static minimum-phase EQ. Each band is a stereo biquad, processed in series. */
object MultiEq {
 enum class Type(val label:String){BELL("Bell"),LOW_SHELF("Low shelf"),HIGH_SHELF("High shelf"),HIGH_PASS("High pass"),LOW_PASS("Low pass"),NOTCH("Notch")}
 data class Band(val id:String,val type:Type=Type.BELL,val hz:Float=1000f,val gain:Float=0f,val q:Float=1f,val enabled:Boolean=true)
 const val MAX_BANDS=24
 fun defaultBands()=listOf(Band("low",Type.LOW_SHELF,80f),Band("mid",Type.BELL,1000f),Band("high",Type.HIGH_SHELF,10000f))
 fun gainType(t:Type)=t==Type.BELL||t==Type.LOW_SHELF||t==Type.HIGH_SHELF
 fun coefficients(b:Band):FxAnalysis.Biquad {
  if(!b.enabled)return FxAnalysis.Biquad(1.0,0.0,0.0,0.0,0.0)
  val w=2*PI*b.hz.coerceIn(20f,20000f)/48000.0;val c=cos(w);val s=sin(w);val alpha=s/(2*b.q.coerceIn(.1f,12f));val amp=10.0.pow(b.gain.coerceIn(-18f,18f)/40.0)
  fun norm(b0:Double,b1:Double,b2:Double,a0:Double,a1:Double,a2:Double)=FxAnalysis.Biquad(b0/a0,b1/a0,b2/a0,a1/a0,a2/a0)
  return when(b.type){
   Type.BELL->FxAnalysis.bell(b.hz,b.gain,b.q)
   Type.HIGH_PASS->norm((1+c)/2,-(1+c),(1+c)/2,1+alpha,-2*c,1-alpha)
   Type.LOW_PASS->norm((1-c)/2,1-c,(1-c)/2,1+alpha,-2*c,1-alpha)
   Type.NOTCH->norm(1.0,-2*c,1.0,1+alpha,-2*c,1-alpha)
   Type.LOW_SHELF->{val d=sqrt(amp)*sqrt(2.0)*s
    norm(amp*((amp+1)-(amp-1)*c+d),2*amp*((amp-1)-(amp+1)*c),amp*((amp+1)-(amp-1)*c-d),(amp+1)+(amp-1)*c+d,-2*((amp-1)+(amp+1)*c),(amp+1)+(amp-1)*c-d)}
   Type.HIGH_SHELF->{val d=sqrt(amp)*sqrt(2.0)*s
    norm(amp*((amp+1)+(amp-1)*c+d),-2*amp*((amp-1)+(amp+1)*c),amp*((amp+1)+(amp-1)*c-d),(amp+1)-(amp-1)*c+d,2*((amp-1)-(amp+1)*c),(amp+1)-(amp-1)*c-d)}
  }
 }
 fun response(bands:List<Band>,hz:Double)=bands.sumOf{b->
  val k=coefficients(b);val w=2*PI*hz/48000
  val nr=k.b0+k.b1*cos(w)+k.b2*cos(2*w);val ni=-k.b1*sin(w)-k.b2*sin(2*w)
  val dr=1+k.a1*cos(w)+k.a2*cos(2*w);val di=-k.a1*sin(w)-k.a2*sin(2*w)
  10*log10(((nr*nr+ni*ni)/(dr*dr+di*di)).coerceAtLeast(1e-12))
 }
 class Processor {
  private class State(val type:Type){val z1=DoubleArray(2);val z2=DoubleArray(2)}
  private val states=HashMap<String,State>();private var previous:List<Band>?=null
  private var active=emptyList<Pair<Band,FxAnalysis.Biquad>>()
  fun process(bands:List<Band>,l:FloatArray,r:FloatArray,n:Int){
   if(previous!==bands){active=bands.take(MAX_BANDS).filter{it.enabled}.map{it to coefficients(it)}
    states.keys.retainAll(active.map{it.first.id}.toSet());previous=bands}
   for((b,k) in active){val old=states[b.id];val st=if(old?.type==b.type)old else State(b.type).also{states[b.id]=it}
    for(i in 0 until n)for(ch in 0..1){val buf=if(ch==0)l else r;val x=buf[i].toDouble();val y=k.b0*x+st.z1[ch];st.z1[ch]=k.b1*x-k.a1*y+st.z2[ch];st.z2[ch]=k.b2*x-k.a2*y;buf[i]=y.toFloat()}
   }
  }
 }
}
