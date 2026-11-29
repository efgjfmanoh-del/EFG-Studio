package com.efg.studio
import kotlin.math.*
/** Original 48 kHz DSP, not circuit emulation. */
object CharacterDsp {
 private fun pole(hz:Float)=1-exp(-2f*PI.toFloat()*hz/48000f)
 private fun db(v:Float)=10f.pow(v/20f)
 private fun shape(x:Float,m:Int):Float=when(m){0->tanh(x);1->tanh(x+.25f)-tanh(.25f);2->x/sqrt(1+x*x);3->x.coerceIn(-.8f,.8f);else->tanh(x+.15f*sin(x*2))}
 class Processor(private val model:String){
  private val low=FloatArray(2);private val high=FloatArray(2);private val tone=FloatArray(2);private val out=FloatArray(2);private val env=FloatArray(2)
  private val dc=FloatArray(2);private val prev=FloatArray(2);private val buffers=Array(2){FloatArray(2402)}
  private val apx=Array(2){FloatArray(6)};private val apy=Array(2){FloatArray(6)};private val fb=FloatArray(2)
  private var pos=0;private var phase=0.0
  fun process(s:Inserts.Slot,l:FloatArray,r:FloatArray,n:Int){
   val wet=s.mix.coerceIn(0f,1f)
   if(model==PluginVariants.AIR){
    val mid=s.a.coerceIn(0f,100f)/100;val air=s.b.coerceIn(0f,100f)/100;val g=db(s.c.coerceIn(-12f,12f));val p1=pole(3000f);val p2=pole(9000f)
    for(i in 0 until n)for(ch in 0..1){val buf=if(ch==0)l else r;val x=buf[i]/32768f;low[ch]+=p1*(x-low[ch]);high[ch]+=p2*(x-high[ch]);val m=high[ch]-low[ch];val h=x-high[ch];env[ch]+=.003f*(abs(h)+abs(m)-env[ch]);val dyn=1/(1+5*env[ch]);val v=x+dyn*(mid*(m+.35f*tanh(m*3))+air*(h+.35f*tanh(h*3)));buf[i]=(x*(1-wet)+v*g*wet)*32768f};return
   }
   if(model==PluginVariants.MULTI){
    val bands=List(3){PluginVariants.band(s,"sat"+it)};val drive=FloatArray(3){db(bands[it].gain.coerceIn(0f,18f))};val amount=FloatArray(3){if(bands[it].enabled)bands[it].range.coerceIn(0f,18f)/18f else 0f}
    val lp=pole(s.a.coerceIn(80f,1000f));val hp=pole(s.b.coerceIn(1500f,10000f))
    for(i in 0 until n)for(ch in 0..1){val buf=if(ch==0)l else r;val x=buf[i]/32768f;low[ch]+=lp*(x-low[ch]);high[ch]+=hp*(x-high[ch]);var v=x
     for(k in 0..2){val b=when(k){0->low[ch];1->high[ch]-low[ch];else->x-high[ch]};if(amount[k]>0f&&drive[k]>1f)v+=(shape(b*drive[k],bands[k].q.roundToInt().coerceIn(1,5)-1)-b)*amount[k]}
     buf[i]=(x+(v-x)*wet)*32768f
    };return
   }
   if(model in PluginVariants.drives){
    val drive=db(s.a.coerceIn(0f,30f)+if(s.extra2>=.5f)14f else 0f);val gain=db(s.b.coerceIn(-24f,6f));val lo=pole(s.attack.coerceIn(20f,1000f));val hi=pole(s.release.coerceIn(1000f,20000f));val mode=s.c.roundToInt().coerceIn(0,4)
    for(i in 0 until n)for(ch in 0..1){val buf=if(ch==0)l else r;val raw=buf[i]/32768f;low[ch]+=lo*(raw-low[ch]);val x=raw-low[ch];tone[ch]+=.18f*(x-tone[ch]);val z=(x+s.extra.coerceIn(-1f,1f)*.8f*(x-2*tone[ch]))*drive
     val v=shape(z,mode);val blocked=v-prev[ch]+.997f*dc[ch];prev[ch]=v;dc[ch]=blocked;out[ch]+=hi*(blocked-out[ch]);buf[i]=(raw*(1-wet)+out[ch]*gain*wet)*32768f};return
   }
   val rate=s.a.coerceIn(.05f,12f);val depth=s.b.coerceIn(0f,100f)/100f;val feedback=s.extra.coerceIn(0f,.75f)
   for(i in 0 until n){val wave=sin(phase).toFloat()
    for(ch in 0..1){val buf=if(ch==0)l else r;val dry=buf[i];val osc=sin(phase+ch*PI/2).toFloat()
     val v=when(model){
     "tremolo"->dry*(1-depth*(1-wave)*.5f)
     "auto-pan"->dry*(1-depth*(1-(if(ch==0)wave else -wave))*.5f)
     "phaser"->{val t=tan(PI*(250f+depth*1800f*(1+osc)*.5f)/48000).toFloat();val a=(1-t)/(1+t);var p=dry+feedback*fb[ch];for(k in 0..5){val q=-a*p+apx[ch][k]+a*apy[ch][k];apx[ch][k]=p;apy[ch][k]=q;p=q};fb[ch]=p;(dry+p)*.5f}
     else->{val delay=if(model=="flanger")48f+depth*160f*(1+osc)else 600f+depth*350f*osc;val d=delay.toInt();val frac=delay-d;val b=buffers[ch];val z=b[(pos-d+b.size)%b.size]*(1-frac)+b[(pos-d-1+b.size)%b.size]*frac;b[pos]=dry+(if(model=="flanger")feedback*z else 0f);if(model=="flanger")(dry+z)*.5f else z}
     };buf[i]=dry*(1-wet)+v*wet
    };pos=(pos+1)%buffers[0].size;phase+=2*PI*rate/48000;if(phase>=2*PI)phase-=2*PI
   }
  }
 }
}
