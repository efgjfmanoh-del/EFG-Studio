package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Offline PCM16 48 kHz meter. BS.1770 K-weighting + 400 ms / 100 ms gated blocks.
 * Cubic 4x intersample estimate is NOT a compliant true-peak meter. */
object MasterMeter {
 data class Result(val integrated:Double?,val shortTerm:Double?,val samplePeak:Double?,val estimatedPeak:Double?,val frames:Int)
 private class Biquad(val b0:Double,val b1:Double,val b2:Double,val a1:Double,val a2:Double){
  private var z1=0.0;private var z2=0.0
  fun step(x:Double):Double {val y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y}
 }
 private class KWeight{
  val shelf=Biquad(1.53512485958697,-2.69169618940638,1.19839281085285,-1.69065929318241,.73248077421585)
  val high=Biquad(1.0,-2.0,1.0,-1.99004745483398,.99007225036621)
  fun step(x:Double)=high.step(shelf.step(x))
 }
 private fun loud(e:Double):Double?=if(e>0&&e.isFinite())-.691+10*log10(e)else null
 private fun peak(x:Double):Double?=if(x>0)20*log10(x)else null
 fun cubic(a:Double,b:Double,c:Double,d:Double,t:Double):Double=b+.5*t*(c-a+t*(2*a-5*b+4*c-d+t*(3*(b-c)+d-a)))
 fun integrated(energies:List<Double>):Double?{
  val absolute=energies.filter{(loud(it)?:Double.NEGATIVE_INFINITY)>=-70.0}
  if(absolute.isEmpty())return null
  val gate=(loud(absolute.average())?:return null)-10
  val relative=absolute.filter{(loud(it)?:Double.NEGATIVE_INFINITY)>=gate}
  return if(relative.isEmpty())null else loud(relative.average())
 }
 fun analyze(file:File):Result{
  val info=Wav.info(file);val channels=info.channels;val filters=Array(channels){KWeight()}
  val hist=Array(channels){DoubleArray(4)};val blocks=ArrayList<Double>();val hundred=4800;val bins=ArrayList<Double>()
  var sum=0.0;var count=0;var sp=0.0;var tp=0.0;var pos=0
  RandomAccessFile(file,"r").use{f->
   f.seek(info.offset);val data=ByteArray(4096*channels*2)
   while(pos<info.frames){val n=min(4096,info.frames-pos);f.readFully(data,0,n*channels*2)
    for(i in 0 until n){
     for(ch in 0 until channels){val k=(i*channels+ch)*2
      val x=((data[k].toInt() and 255) or (data[k+1].toInt() shl 8)).toShort()/32768.0
      sp=max(sp,abs(x));val h=hist[ch];h[0]=h[1];h[1]=h[2];h[2]=h[3];h[3]=x
      if(pos+i>=3)for(j in 1..3)tp=max(tp,abs(cubic(h[0],h[1],h[2],h[3],j*.25)))
      val y=filters[ch].step(x);sum+=y*y
     }
     count++
     if(count==hundred){bins.add(sum/hundred);count=0;sum=0.0;if(bins.size>=4)blocks.add((bins[bins.size-1]+bins[bins.size-2]+bins[bins.size-3]+bins[bins.size-4])/4)}
    };pos+=n
   }
  }
  val short=if(bins.size>=30)loud(bins.takeLast(30).average())else null
  return Result(integrated(blocks),short,peak(sp),peak(max(sp,tp)),info.frames)
 }
}
