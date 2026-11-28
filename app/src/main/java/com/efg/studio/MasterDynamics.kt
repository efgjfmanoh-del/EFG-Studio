package com.efg.studio
import kotlin.math.*
/** Linked stereo dynamics in PCM16-scaled float units. No lookahead or new monitoring latency. */
object MasterDynamics {
 enum class Mode(val label:String,val threshold:Float,val ratio:Float,val attack:Float,val release:Float){
  LEGACY("Original",0f,1f,1f,100f), CLEAN("Limitação limpa",0f,1f,1f,120f),
  GLUE("Coesão natural",-18f,1.6f,25f,180f), DENSE("Presença firme",-22f,2.4f,12f,130f)
 }
 fun mode(name:String)=Mode.entries.firstOrNull{it.name==name}?:Mode.LEGACY
 class Processor {
  private var config:Wav.Master?=null
  private var compressor=1f;private var limiter=1f;private var gain=1f
  private var attack=0f;private var release=0f;private var limitRelease=0f;private var gainSmooth=0f
  private var threshold=1f;private var ceiling=32767f;private var targetGain=1f;private var ratio=1f
  var left=0f;private set
  var right=0f;private set
  var reduction=0f;private set
  fun configure(m:Wav.Master){
   if(config==m)return
   if(config?.enabled!=m.enabled||config?.mode!=m.mode){compressor=1f;limiter=1f;gain=10f.pow(m.gainDb.coerceIn(-12f,12f)/20f)}
   config=m
   val mode=m.mode;ratio=mode.ratio;threshold=10f.pow(mode.threshold/20f)*32768f
   attack=FxSuite.smoothing(mode.attack);release=FxSuite.smoothing(mode.release);limitRelease=FxSuite.smoothing(mode.release);gainSmooth=FxSuite.smoothing(12f)
   targetGain=10f.pow(m.gainDb.coerceIn(-12f,12f)/20f)
   ceiling=32767f*10f.pow(m.ceilingDb.coerceIn(-6f,-.1f)/20f)
  }
  fun process(l:Float,r:Float){
   val peak=max(abs(l),abs(r))
   val desired=if(ratio>1f&&peak>threshold)(threshold/peak).pow(1f-1f/ratio)else 1f
   val coefficient=if(desired<compressor)attack else release
   compressor=coefficient*compressor+(1-coefficient)*desired
   gain=gainSmooth*gain+(1-gainSmooth)*targetGain
   val pre=compressor*gain;val p=peak*pre
   val cap=if(p>ceiling)ceiling/p else 1f
   limiter=if(cap<limiter)cap else limitRelease*limiter+(1-limitRelease)*cap
   val g=pre*limiter
   left=l*g;right=r*g;reduction=compressor*limiter
  }
 }
}
