package com.efg.studio
import kotlin.math.min
/** Single native monitor processor, owned by the session worker. */
internal class LiveTuneShift:AutoCloseable {
 companion object {const val DELAY=768;private const val BLOCK=256}
 private var handle=0L
 fun reset(){if(handle!=0L)NativeDsp.resetLiveShift(handle)}
 fun process(input:FloatArray,out:FloatArray,n:Int,hz:Double?,semitones:Double,speedMs:Float,preserve:Boolean=false){
  require(n in 0..min(input.size,out.size)&&input!==out)
  if(n==0)return
  if(handle==0L){handle=NativeDsp.createLiveShift();check(handle!=0L){"EFG Tune: motor nativo indisponível"}}
  var at=0
  while(at<n){val count=min(BLOCK,n-at);check(NativeDsp.processLiveShift(handle,input,out,at,count,hz?:0.0,semitones,speedMs,preserve)){"EFG Tune: bloco nativo inválido"};at+=count}
 }
 override fun close(){val h=handle;handle=0;if(h!=0L)NativeDsp.destroyLiveShift(h)}
}
