package com.efg.studio
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*

/** Offline noise reduction: Hann STFT, noise power profile from the user-confirmed lead-in.
 * Fixed-length output, bounded memory, no edits to the source. Not speech separation. */
object ClipDenoise {
 const val N=1024
 const val HOP=512
 const val PROFILE=12000
 private val win=DoubleArray(N){sqrt(.5-.5*cos(2*PI*(it+.5)/N))}
 internal fun fft(re:DoubleArray,im:DoubleArray,inverse:Boolean){
  val n=re.size;require(n==im.size&&n>0&&(n and (n-1))==0)
  var j=0
  for(i in 1 until n){var bit=n shr 1;while((j and bit)!=0){j=j xor bit;bit=bit shr 1};j=j xor bit;if(i<j){val r=re[i];re[i]=re[j];re[j]=r;val v=im[i];im[i]=im[j];im[j]=v}}
  var len=2
  while(len<=n){
   val angle=(if(inverse)2 else -2)*PI/len;val cr=cos(angle);val ci=sin(angle)
   for(i in 0 until n step len){var wr=1.0;var wi=0.0
    for(k in 0 until len/2){val a=i+k;val b=a+len/2;val r=re[b]*wr-im[b]*wi;val v=re[b]*wi+im[b]*wr
     re[b]=re[a]-r;im[b]=im[a]-v;re[a]+=r;im[a]+=v
     val next=wr*cr-wi*ci;wi=wr*ci+wi*cr;wr=next
    }
   };len*=2
  }
  if(inverse)for(i in 0 until n){re[i]/=n.toDouble();im[i]/=n.toDouble()}
 }
 fun render(src:File,dst:File,noiseStart:Int,strength:Float=.65f){
  require(src.canonicalFile!=dst.canonicalFile)
  val info=Wav.info(src);require(noiseStart>=0&&noiseStart.toLong()+PROFILE<=info.frames){"Necessário trecho inicial de ruído de 250 ms."}
  require(strength.isFinite()&&strength in 0f..1f)
  val channels=info.channels;val profile=Array(channels){DoubleArray(N)};val re=DoubleArray(N);val im=DoubleArray(N)
  val raw=ByteArray(N*info.frameBytes)
  fun sample(i:Int,ch:Int)=PcmSamples.read(raw,(i*channels+ch)*info.sampleBytes,info.bits).toDouble()
  try{RandomAccessFile(src,"r").use{f->
   var windows=0
   for(at in noiseStart..(noiseStart+PROFILE-N) step HOP){
    f.seek(info.offset+at.toLong()*info.frameBytes);f.readFully(raw)
    for(ch in 0 until channels){for(i in 0 until N){re[i]=sample(i,ch)*win[i];im[i]=0.0};fft(re,im,false);for(k in 0 until N)profile[ch][k]+=re[k]*re[k]+im[k]*im[k]}
    windows++
   }
   for(ch in 0 until channels)for(k in 0 until N)profile[ch][k]/=windows.toDouble()
   RandomAccessFile(dst,"rw").use{out->
    out.setLength(0);Wav.header(out,channels,info.frames,info.bits)
    val previous=Array(channels){DoubleArray(HOP)};val block=Array(channels){DoubleArray(N)};val bytes=ByteArray(HOP*info.frameBytes)
    var at=-HOP;var written=0
    while(written<info.frames){
     raw.fill(0);val start=max(0,at);val stop=min(info.frames,at+N)
     if(stop>start){f.seek(info.offset+start.toLong()*info.frameBytes);f.readFully(raw,(start-at)*info.frameBytes,(stop-start)*info.frameBytes)}
     for(ch in 0 until channels){
      for(i in 0 until N){re[i]=sample(i,ch)*win[i];im[i]=0.0};fft(re,im,false)
      for(k in 0 until N){val p=re[k]*re[k]+im[k]*im[k];val floor=1.0-strength*.85
       val g=sqrt((1.0-strength*profile[ch][k]*1.5/p.coerceAtLeast(1e-9)).coerceIn(floor*floor,1.0))
       re[k]*=g;im[k]*=g
      };fft(re,im,true)
      for(i in 0 until N)block[ch][i]=re[i]*win[i]
     }
     if(at>=0){val count=min(HOP,info.frames-written)
      for(i in 0 until count)for(ch in 0 until channels){val p=(i*channels+ch)*info.sampleBytes;PcmSamples.write(bytes,p,(previous[ch][i]+block[ch][i]).toFloat(),info.bits)}
      out.write(bytes,0,count*info.frameBytes);written+=count
     }
     for(ch in 0 until channels)block[ch].copyInto(previous[ch],0,HOP,N)
     at+=HOP
    }
    PcmSamples.pad(out,info.frames,info.frameBytes);out.fd.sync()
   }
  }}catch(e:Exception){dst.delete();throw e}
  check(Wav.info(dst)==info.copy(offset=44L))
 }
}
