package com.efg.studio
import kotlin.math.*

/** Native stereo inserts, 48 kHz, floating-point PCM units. State belongs to one slot. */
object FxSuite {
 fun db(v:Float)=10f.pow(v/20f)
 fun smoothing(ms:Float)=exp(-1f/(48f*ms.coerceAtLeast(.1f)))
 fun tuneTail(slots:List<Inserts.Slot>?):Int=slots.orEmpty().count{it.enabled&&it.kind==Inserts.Kind.TUNE}*1408
 fun tailFrames(slots:List<Inserts.Slot>?):Int=tuneTail(slots)+(if(slots.orEmpty().any{it.enabled&&it.mix>0f&&it.kind in listOf(Inserts.Kind.REVERB,Inserts.Kind.DELAY,Inserts.Kind.CHORUS)})48000*8 else 0)
 private class StereoRoom(private val model:String) {
  private class Line(val length:Int){
   val data=FloatArray(length);var pos=0;var filtered=0f
   fun comb(input:Float,feedback:Float,damping:Float):Float{val y=data[pos];filtered+=(1-damping)*(y-filtered);data[pos]=input+feedback*filtered;if(++pos==length)pos=0;return y}
   fun diffuse(input:Float):Float{val y=data[pos];val out=y-input*.5f;data[pos]=input+out*.5f;if(++pos==length)pos=0;return out}
  }
  private val combs=Array(2){ch->(if(model=="plate")intArrayOf(853,1091,1297,1559,1867,2089,2477,2903)else intArrayOf(1493,1601,1747,1867,1999,2131,2281,2473)).map{Line(it+ch*23)}.toTypedArray()}
  private val allpass=Array(2){ch->intArrayOf(347,113,53).map{Line(it+ch*11)}.toTypedArray()}
  private val feedback=Array(2){FloatArray(8)}
  private var priorDecay=Float.NaN
  fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int){
   val room=s.a.coerceIn(.1f,1f);val decay=s.b.coerceIn(.1f,5f);val ambience=model==ReferenceMixPresets.AMBIENCE;val damping=if(ambience)exp(-2f*PI.toFloat()*s.c.coerceIn(200f,16000f)/48000f)else s.c.coerceIn(0f,.95f);val wet=s.mix.coerceIn(0f,1f)
   val width=if(ambience)s.extra.coerceIn(0f,1f)*2f else 1f
   if(decay!=priorDecay){for(ch in 0..1)for(k in 0..7)feedback[ch][k]=10f.pow(-3f*combs[ch][k].length/(48000f*decay)).coerceAtMost(.96f);priorDecay=decay}
   for(i in 0 until n){val x=l[i];val y=r[i];val cross=.35f*room;var wetL=0f;var wetR=0f
    for(ch in 0..1){val dry=if(ch==0)x else y;val other=if(ch==0)y else x;val input=(dry*(1-cross)+other*cross)*.25f
     var sum=0f;for(k in 0..7)sum+=combs[ch][k].comb(input,feedback[ch][k],damping)
     var value=sum*.5f;for(line in allpass[ch])value=line.diffuse(value)
     if(ch==0)wetL=value else wetR=value
    }
    val mid=(wetL+wetR)*.5f;val side=(wetL-wetR)*.5f*width
    l[i]=x*(1-wet)+(mid+side)*wet;r[i]=y*(1-wet)+(mid-side)*wet
   }
  }
 }
 class Processor(private val kind:Inserts.Kind,private val model:String=""){
  private var size=when(kind){Inserts.Kind.DELAY->96002;Inserts.Kind.REVERB->1;Inserts.Kind.CHORUS->2402;else->1}
  private var dl=FloatArray(size);private var dr=FloatArray(size)
  private var pos=0;private var phase=0.0
  private val lo=FloatArray(2);private val hi=FloatArray(2)
  private val z1=DoubleArray(2);private val z2=DoubleArray(2)
  private val damp=FloatArray(2)
  private val delayHighPass=FloatArray(2)
  private val roomNetwork=if(kind==Inserts.Kind.REVERB)StereoRoom(model)else null
  private var delaySmoothed=0f
  private val wetRamp=ParameterRamp(240);private val feedbackRamp=ParameterRamp(480);private val widthRamp=ParameterRamp(240)
  private val character=if(model in PluginVariants.names&&kind in listOf(Inserts.Kind.SATURATOR,Inserts.Kind.CHORUS))CharacterDsp.Processor(model)else null
  private val gains=FloatArray(3){1f}
  private var previousBands:Inserts.Slot?=null
  private val thresholds=FloatArray(3);private val ratios=FloatArray(3);private val makeup=FloatArray(3);private val attacks=FloatArray(3);private val releases=FloatArray(3);private val bandEnabled=BooleanArray(3)
  private var env=1f;private var hold=0;private var gateOpen=false
  var reduction=0f;private set
  fun bandReduction(index:Int)=if(kind==Inserts.Kind.MULTIBAND&&index in gains.indices)(-20f*log10(gains[index].coerceAtLeast(.000001f))).coerceAtLeast(0f)else 0f
  private fun idx(n:Int)=(pos-n+size)%size
  private fun read(a:FloatArray,delay:Float):Float{val d=delay.coerceIn(1f,(size-2).toFloat());val i=d.toInt();val f=d-i;return a[idx(i)]*(1-f)+a[idx(i+1)]*f}
  private fun ensureDelay(frames:Int){val next=frames.coerceIn(2,288000)+2;if(next<=size)return;val a=FloatArray(next);val b=FloatArray(next);for(i in 1 until size){a[next-i]=dl[idx(i)];b[next-i]=dr[idx(i)]};dl=a;dr=b;size=next;pos=0}
  private fun step(){pos++;if(pos==size)pos=0}
  private fun target(peak:Float,threshold:Float,ratio:Float)=if(peak>threshold)(threshold/peak).pow(1-1/ratio)else 1f
  fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int){
   val wet=s.mix.coerceIn(0f,1f);val attack=smoothing(s.attack.coerceIn(.1f,100f));val release=smoothing(s.release.coerceIn(10f,1000f))
   reduction=0f
   if(character!=null){character.process(s,l,r,n);return}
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
      val t=if(model=="expander")(peak/threshold).coerceIn(floor,1f)else if(gateOpen)1f else floor
      val coef=if(t>env)attack else release;env=coef*env+(1-coef)*t
      val g=1-wet+wet*env;l[i]*=g;r[i]*=g
     }
    }
    Inserts.Kind.LIMITER->{
     val ceil=db(s.a.coerceIn(-12f,-.1f))*32767f;val input=db(s.b.coerceIn(0f,18f))
     for(i in 0 until n){val x=if(model=="soft")32768f*tanh(l[i]*input/32768f)else l[i]*input;val y=if(model=="soft")32768f*tanh(r[i]*input/32768f)else r[i]*input;val peak=max(abs(x),abs(y));val t=if(peak>ceil)ceil/peak else 1f
      env=if(t<env)t else release*env+(1-release)*t
      l[i]=x*env;r[i]=y*env}
    }
    Inserts.Kind.MULTIBAND->{
     val crossoverL=exp(-2f*PI.toFloat()*s.extra.coerceIn(100f,500f)/48000);val crossoverH=exp(-2f*PI.toFloat()*s.extra2.coerceIn(1500f,8000f)/48000)
     if(previousBands!=s){for(k in 0..2){val band=Inserts.bandDynamics(s,k);thresholds[k]=db(band.threshold.coerceIn(-48f,0f))*32768f;ratios[k]=band.ratio.coerceIn(1f,20f);makeup[k]=db(band.makeup.coerceIn(-6f,12f));attacks[k]=smoothing(band.attack.coerceIn(.1f,100f));releases[k]=smoothing(band.release.coerceIn(10f,1000f));bandEnabled[k]=band.enabled};previousBands=s}
     for(i in 0 until n){val x=l[i];val y=r[i]
      lo[0]=crossoverL*lo[0]+(1-crossoverL)*x;lo[1]=crossoverL*lo[1]+(1-crossoverL)*y
      hi[0]=crossoverH*hi[0]+(1-crossoverH)*x;hi[1]=crossoverH*hi[1]+(1-crossoverH)*y
      var outL=0f;var outR=0f
      for(k in 0..2){val a=when(k){0->lo[0];1->hi[0]-lo[0];else->x-hi[0]};val b=when(k){0->lo[1];1->hi[1]-lo[1];else->y-hi[1]}
       val t=if(bandEnabled[k])target(max(abs(a),abs(b)),thresholds[k],ratios[k])else 1f;val g=gains[k];val coef=if(t<g)attacks[k] else releases[k];gains[k]=if(bandEnabled[k])coef*g+(1-coef)*t else 1f;val gain=if(bandEnabled[k])gains[k]*makeup[k] else 1f;outL+=a*gain;outR+=b*gain}
      l[i]=x*(1-wet)+outL*wet;r[i]=y*(1-wet)+outR*wet
     };env=gains.minOrNull()?:1f
    }
    Inserts.Kind.DELAY->{
     val delay=(s.a.coerceIn(10f,6000f)*48);val filtered=model==ReferenceMixPresets.FILTERED_DELAY
     val spread=if(filtered)s.extra.coerceIn(0f,1f)*576f else 0f
     ensureDelay(ceil(delay+spread).toInt());val feedback=s.b.coerceIn(0f,.8f);val ping=!filtered&&s.c>=.5f
     val hp=if(filtered)exp(-2f*PI.toFloat()*s.attack.coerceIn(20f,2000f)/48000f)else 0f
     val lp=if(filtered)exp(-2f*PI.toFloat()*s.release.coerceIn(1000f,20000f)/48000f)else 0f
     val output=if(filtered)db(s.c.coerceIn(-18f,6f))else 1f
     val damping=s.extra.coerceIn(0f,.95f)
     if(delaySmoothed==0f)delaySmoothed=delay
     wetRamp.target(wet);feedbackRamp.target(feedback)
     for(i in 0 until n){val wet=wetRamp.next();val feedback=feedbackRamp.next();delaySmoothed+=.001f*(delay-delaySmoothed);val x=l[i];val y=r[i];val a=read(dl,delaySmoothed);val b=read(dr,delaySmoothed+spread)
      if(filtered){delayHighPass[0]=hp*delayHighPass[0]+(1-hp)*a;delayHighPass[1]=hp*delayHighPass[1]+(1-hp)*b;damp[0]=lp*damp[0]+(1-lp)*(a-delayHighPass[0]);damp[1]=lp*damp[1]+(1-lp)*(b-delayHighPass[1])}
      else{damp[0]=damping*damp[0]+(1-damping)*a;damp[1]=damping*damp[1]+(1-damping)*b}
      dl[pos]=x+feedback*(if(ping)damp[1]else damp[0]);dr[pos]=y+feedback*(if(ping)damp[0]else damp[1]);if(model=="tape"){dl[pos]=32768f*tanh(dl[pos]/32768f);dr[pos]=32768f*tanh(dr[pos]/32768f)}
      if(filtered){l[i]=(x+damp[0]*wet)*output;r[i]=(y+damp[1]*wet)*output}else{l[i]=x*(1-wet)+a*wet;r[i]=y*(1-wet)+b*wet};step()}
    }
    Inserts.Kind.REVERB->roomNetwork!!.process(s,l,r,n)
    Inserts.Kind.CHORUS->{
     if(model==ReferenceMixPresets.STEREO_TREMOLO){
      val rate=.05+11.95*s.a.coerceIn(0f,100f)/100.0;val depth=s.b.coerceIn(0f,100f)/100f*wet;val spread=s.c.coerceIn(0f,180f)*PI/180
      for(i in 0 until n){l[i]*=(1-depth*(1-sin(phase))*.5).toFloat();r[i]*=(1-depth*(1-sin(phase+spread))*.5).toFloat();phase+=2*PI*rate/48000;if(phase>=2*PI)phase-=2*PI};return
     }
     val rate=s.a.coerceIn(.1f,5f);val depth=s.b.coerceIn(1f,12f)*48
     for(i in 0 until n){val x=l[i];val y=r[i];val a=read(dl,720f+depth*sin(phase).toFloat());val b=read(dr,720f+depth*sin(phase+PI/2).toFloat())
      dl[pos]=x;dr[pos]=y;val ca=if(model=="bbd"){damp[0]+=.35f*(a-damp[0]);damp[0]}else a;val cb=if(model=="bbd"){damp[1]+=.35f*(b-damp[1]);damp[1]}else b;l[i]=x*(1-wet)+ca*wet;r[i]=y*(1-wet)+cb*wet;phase+=2*PI*rate/48000;if(phase>2*PI)phase-=2*PI;step()}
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
     if(model==ReferenceMixPresets.GAIN){widthRamp.target(db(s.a.coerceIn(-24f,24f)));for(i in 0 until n){val gain=widthRamp.next();l[i]*=gain;r[i]*=gain};return}
     val width=s.a.coerceIn(0f,2f);widthRamp.target(1-wet+wet*width)
     for(i in 0 until n){val g=widthRamp.next();val mid=(l[i]+r[i])*.5f;val side=(l[i]-r[i])*.5f*g;l[i]=mid+side;r[i]=mid-side}
    }
    else->Unit
   }
   reduction=(-20f*log10((if(kind==Inserts.Kind.GATE)1-wet+wet*env else env).coerceAtLeast(.000001f))).coerceAtLeast(0f)
  }
 }
}
