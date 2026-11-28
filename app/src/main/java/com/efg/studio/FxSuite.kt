package com.efg.studio
import kotlin.math.*

/** Native stereo inserts, 48 kHz, floating-point PCM units. State belongs to one slot. */
object FxSuite {
 fun db(v:Float)=10f.pow(v/20f)
 fun smoothing(ms:Float)=exp(-1f/(48f*ms.coerceAtLeast(.1f)))
 fun tailFrames(slots:List<Inserts.Slot>?):Int=if(slots.orEmpty().any{it.enabled&&it.mix>0f&&it.kind in listOf(Inserts.Kind.REVERB,Inserts.Kind.DELAY,Inserts.Kind.CHORUS)})48000*8 else 0
 class Processor(private val kind:Inserts.Kind){
  private val size=when(kind){Inserts.Kind.DELAY->96002;Inserts.Kind.REVERB->16384;Inserts.Kind.CHORUS->2402;else->1}
  private val dl=FloatArray(size);private val dr=FloatArray(size)
  private var pos=0;private var phase=0.0
  private val lo=FloatArray(2);private val hi=FloatArray(2)
  private val z1=DoubleArray(2);private val z2=DoubleArray(2)
  private val damp=FloatArray(2)
  private val gains=FloatArray(3){1f}
  private var env=1f;private var hold=0;private var gateOpen=false
  var reduction=0f;private set
  private fun idx(n:Int)=(pos-n+size)%size
  private fun read(a:FloatArray,delay:Float):Float{val d=delay.coerceIn(1f,(size-2).toFloat());val i=d.toInt();val f=d-i;return a[idx(i)]*(1-f)+a[idx(i+1)]*f}
  private fun step(){pos++;if(pos==size)pos=0}
  private fun target(peak:Float,threshold:Float,ratio:Float)=if(peak>threshold)(threshold/peak).pow(1-1/ratio)else 1f
  fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int){
   val wet=s.mix.coerceIn(0f,1f);val attack=smoothing(s.attack.coerceIn(.1f,100f));val release=smoothing(s.release.coerceIn(10f,1000f))
   reduction=0f
   when(kind){
    Inserts.Kind.DYNAMIC_EQ,Inserts.Kind.DEESSER->{
     val hz=s.a.coerceIn(20f,18000f);val q=if(kind==Inserts.Kind.DEESSER)1.4f else s.c.coerceIn(.1f,12f)
     val w=2*PI*hz/48000;val alpha=sin(w)/(2*q);val a0=1+alpha
     val b0=alpha/a0;val a1=-2*cos(w)/a0;val a2=(1-alpha)/a0
     val threshold=db(s.b.coerceIn(-60f,0f))*32768f
     val maxReduction=db(-s.extra.coerceIn(0f,18f))
     for(i in 0 until n){
      val x=l[i];val y=r[i]
      val a=b0*x+z1[0];z1[0]=-a1*a+z2[0];z2[0]=-b0*x-a2*a
      val b=b0*y+z1[1];z1[1]=-a1*b+z2[1];z2[1]=-b0*y-a2*b
      val t=target(max(abs(a),abs(b)).toFloat(),threshold,4f).coerceAtLeast(maxReduction)
      val coef=if(t<env)attack else release;env=coef*env+(1-coef)*t
      l[i]=x+(a*(env-1)*wet).toFloat();r[i]=y+(b*(env-1)*wet).toFloat()
     }
    }
    Inserts.Kind.GATE->{
     val threshold=db(s.a.coerceIn(-80f,-10f))*32768f;val floor=db(-s.b.coerceIn(0f,80f))
     val holdFrames=(s.c.coerceIn(0f,300f)*48).toInt()
     val closeThreshold=threshold*db(-s.extra.coerceIn(0f,12f))
     for(i in 0 until n){
      val peak=max(abs(l[i]),abs(r[i]))
      if(peak>=threshold||(gateOpen&&peak>=closeThreshold)){gateOpen=true;hold=holdFrames}
      else if(hold>0)hold-- else gateOpen=false
      val t=if(gateOpen)1f else floor
      val coef=if(t>env)attack else release;env=coef*env+(1-coef)*t
      val g=1-wet+wet*env;l[i]*=g;r[i]*=g
     }
    }
    Inserts.Kind.LIMITER->{
     val ceil=db(s.a.coerceIn(-12f,-.1f))*32767f;val input=db(s.b.coerceIn(0f,18f))
     for(i in 0 until n){val x=l[i]*input;val y=r[i]*input;val peak=max(abs(x),abs(y));val t=if(peak>ceil)ceil/peak else 1f
      env=if(t<env)t else release*env+(1-release)*t
      l[i]=x*env;r[i]=y*env}
    }
    Inserts.Kind.MULTIBAND->{
     val crossoverL=exp(-2f*PI.toFloat()*s.extra.coerceIn(100f,500f)/48000);val crossoverH=exp(-2f*PI.toFloat()*s.extra2.coerceIn(1500f,8000f)/48000)
     val threshold=db(s.a.coerceIn(-48f,0f))*32768f;val ratio=s.b.coerceIn(1f,20f);val makeup=db(s.c.coerceIn(-6f,12f))
     for(i in 0 until n){val x=l[i];val y=r[i]
      lo[0]=crossoverL*lo[0]+(1-crossoverL)*x;lo[1]=crossoverL*lo[1]+(1-crossoverL)*y
      hi[0]=crossoverH*hi[0]+(1-crossoverH)*x;hi[1]=crossoverH*hi[1]+(1-crossoverH)*y
      var outL=0f;var outR=0f
      for(k in 0..2){val a=when(k){0->lo[0];1->hi[0]-lo[0];else->x-hi[0]};val b=when(k){0->lo[1];1->hi[1]-lo[1];else->y-hi[1]}
       val t=target(max(abs(a),abs(b)),threshold,ratio);val g=gains[k];val coef=if(t<g)attack else release;gains[k]=coef*g+(1-coef)*t;outL+=a*gains[k];outR+=b*gains[k]}
      l[i]=x*(1-wet)+outL*makeup*wet;r[i]=y*(1-wet)+outR*makeup*wet
     };env=gains.minOrNull()?:1f
    }
    Inserts.Kind.DELAY->{
     val delay=(s.a.coerceIn(10f,2000f)*48);val feedback=s.b.coerceIn(0f,.8f);val ping=s.c>=.5f
     val damping=s.extra.coerceIn(0f,.95f)
     for(i in 0 until n){val x=l[i];val y=r[i];val a=read(dl,delay);val b=read(dr,delay)
      damp[0]=damping*damp[0]+(1-damping)*a;damp[1]=damping*damp[1]+(1-damping)*b
      dl[pos]=x+feedback*(if(ping)damp[1]else damp[0]);dr[pos]=y+feedback*(if(ping)damp[0]else damp[1])
      l[i]=x*(1-wet)+a*wet;r[i]=y*(1-wet)+b*wet;step()}
    }
    Inserts.Kind.REVERB->{
     // Four decorrelated feedback taps per channel, bounded loop gain.
     val room=s.a.coerceIn(.1f,1f);val decay=s.b.coerceIn(.1f,5f);val damping=s.c.coerceIn(0f,.95f)
     val d1=(1103*room).toInt().coerceAtLeast(1);val d2=(1789*room).toInt().coerceAtLeast(1);val d3=(2939*room).toInt().coerceAtLeast(1);val d4=(4211*room).toInt().coerceAtLeast(1)
     val fb=10f.pow(-3f*(d1+d2+d3+d4)/4f/(48000f*decay)).coerceIn(0f,.88f)
     for(i in 0 until n){val x=l[i];val y=r[i]
      val a=(dl[idx(d1)]+dl[idx(d3)]+dr[idx(d2)]-dr[idx(d4)])*.25f
      val b=(dr[idx(d1)]+dr[idx(d3)]+dl[idx(d4)]-dl[idx(d2)])*.25f
      damp[0]=damping*damp[0]+(1-damping)*a;damp[1]=damping*damp[1]+(1-damping)*b
      dl[pos]=x+fb*damp[0];dr[pos]=y+fb*damp[1];l[i]=x*(1-wet)+a*wet;r[i]=y*(1-wet)+b*wet;step()}
    }
    Inserts.Kind.CHORUS->{
     val rate=s.a.coerceIn(.1f,5f);val depth=s.b.coerceIn(1f,12f)*48
     for(i in 0 until n){val x=l[i];val y=r[i];val a=read(dl,720f+depth*sin(phase).toFloat());val b=read(dr,720f+depth*sin(phase+PI/2).toFloat())
      dl[pos]=x;dr[pos]=y;l[i]=x*(1-wet)+a*wet;r[i]=y*(1-wet)+b*wet;phase+=2*PI*rate/48000;if(phase>2*PI)phase-=2*PI;step()}
    }
    Inserts.Kind.SATURATOR->{
     val drive=db(s.a.coerceIn(0f,24f));val output=db(s.b.coerceIn(-18f,6f));val mode=s.c.roundToInt().coerceIn(0,5)
     fun shape(x:Float):Float=when(mode){0->tanh(x);1->x/(1+abs(x));else->x.coerceIn(-1f,1f)}
     for(i in 0 until n)for(ch in 0..1){
      val buf=if(ch==0)l else r;val x=buf[i]
      val shaped=if(mode<3)shape(x/32768f*drive)else {
       val v=AnalogColor.sample(x/32768f,drive,mode)
       // Tape-inspired mild high frequency damping; state is local to this insert.
       if(mode==5){lo[ch]+=.72f*(v-lo[ch]);lo[ch]}else v
      }
      buf[i]=x*(1-wet)+shaped*32768f*output*wet
     }
    }
    Inserts.Kind.WIDTH->{
     val width=s.a.coerceIn(0f,2f);val g=1-wet+wet*width
     for(i in 0 until n){val mid=(l[i]+r[i])*.5f;val side=(l[i]-r[i])*.5f*g;l[i]=mid+side;r[i]=mid-side}
    }
    else->Unit
   }
   reduction=(-20f*log10((if(kind==Inserts.Kind.GATE)1-wet+wet*env else env).coerceAtLeast(.000001f))).coerceAtLeast(0f)
  }
 }
}
