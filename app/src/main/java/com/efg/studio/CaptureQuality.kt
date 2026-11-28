package com.efg.studio

/** Diagnostic data, independent of Android; no alteration to PCM. */
object CaptureQuality {
 enum class Mode(val label:String){MIC("MIC · compatibilidade"),RAW("RAW · UNPROCESSED"),VOICE("VOICE_RECOGNITION")}
 fun mode(value:String)=Mode.entries.firstOrNull{it.name==value}?:Mode.MIC
 fun candidates(requested:Mode,rawSupported:Boolean):List<Mode> = when(requested){
  Mode.MIC->listOf(Mode.MIC)
  Mode.VOICE->listOf(Mode.VOICE,Mode.MIC)
  Mode.RAW->if(rawSupported)listOf(Mode.RAW,Mode.VOICE,Mode.MIC)else listOf(Mode.VOICE,Mode.MIC)
 }
 data class Stats(val blocks:Long=0,val p95Ms:Double=0.0,val p99Ms:Double=0.0,val maxMs:Double=0.0,val overBudget:Long=0,val samples:Long=0,val clipped:Long=0,val peak:Float=0f)
 class Meter{
  // 0.1 ms bins, last bin represents >= 100 ms; no per-block allocation.
  private val bins=LongArray(1001)
  private var blocks=0L;private var maxNs=0L;private var over=0L
  private var samples=0L;private var clipped=0L;private var peak=0f
  fun capture(data:ShortArray,n:Int){
   require(n in 0..data.size)
   for(i in 0 until n){val v=data[i].toInt();val a=kotlin.math.abs(v);if(a>peak)peak=a.toFloat();if(v==32767||v== -32768)clipped++}
   samples+=n
  }
  fun captureFloat(data:FloatArray,n:Int){require(n in 0..data.size);for(i in 0 until n){val v=data[i];val a=kotlin.math.abs(v);if(a>peak)peak=a;if(v>=32767.996f||v<=-32768f)clipped++};samples+=n}
  fun work(ns:Long,frames:Int){
   require(ns>=0&&frames>0)
   bins[(ns/100_000L).coerceAtMost(1000).toInt()]++
   blocks++;if(ns>maxNs)maxNs=ns
   if(ns>frames*1_000_000_000L/Wav.RATE)over++
  }
  private fun percentile(percent:Int):Double{
   if(blocks==0L)return 0.0
   val rank=(blocks*percent+99)/100;var sum=0L
   for(i in bins.indices){sum+=bins[i];if(sum>=rank)return if(i==1000)100.0 else (i+1)/10.0}
   return 0.0
  }
  fun snapshot()=Stats(blocks,percentile(95),percentile(99),maxNs/1_000_000.0,over,samples,clipped,peak/32768f)
 }
}
