package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*
/** Non-destructive gain before track inserts and fader. */
object ClipGain{
 const val MIN_DB=-60f
 const val MAX_DB=36f
 fun safe(db:Float)=if(db.isFinite())db.coerceIn(MIN_DB,MAX_DB)else 0f
 fun linear(db:Float)=10f.pow(safe(db)/20f)
 fun normalizeDb(peak:Int):Float?=if(peak<=0)null else safe(-1f-20f*log10(peak.coerceAtMost(32768)/32768f))
 fun peak(file:File,trimIn:Int,trimOut:Int):Int{
  val info=Wav.info(file);var remaining=Wav.clipLength(info.frames,trimIn,trimOut)*info.frameBytes
  var peak=0;val bytes=ByteArray(65532)
  RandomAccessFile(file,"r").use{f->
   f.seek(info.offset+trimIn.toLong()*info.frameBytes)
   while(remaining>0){val n=min(remaining,bytes.size);f.readFully(bytes,0,n)
    for(i in 0 until n step info.sampleBytes){val v=PcmSamples.read(bytes,i,info.bits);peak=max(peak,ceil(abs(v)).toInt())}
    remaining-=n
   }
  }
  return peak
 }
}
