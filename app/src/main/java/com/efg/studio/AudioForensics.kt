package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlin.math.*
import org.json.JSONObject
import org.json.JSONArray

/** Offline, read-only PCM measurements. Heuristics are not causal diagnoses. */
internal object AudioForensics {
 private const val N=1024
 private val edges=intArrayOf(20,80,250,500,1000,2000,4000,8000,16000,24001)
 private fun db(v:Double):Double?=if(v>0.0&&v.isFinite())20*log10(v)else null
 private fun number(v:Double?):Any=v?:JSONObject.NULL
 private fun sha(file:File):String {
  val d=MessageDigest.getInstance("SHA-256")
  file.inputStream().buffered().use{input->val b=ByteArray(65536);while(true){val n=input.read(b);if(n<0)break;d.update(b,0,n)}}
  return d.digest().joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
 }
 private fun fft(re:DoubleArray,im:DoubleArray){
  var j=0
  for(i in 1 until N){var bit=N shr 1;while(j and bit !=0){j=j xor bit;bit=bit shr 1};j=j xor bit
   if(i<j){val t=re[i];re[i]=re[j];re[j]=t}
  }
  var len=2
  while(len<=N){val angle=-2*PI/len;val cr=cos(angle);val ci=sin(angle)
   for(start in 0 until N step len){var wr=1.0;var wi=0.0
    for(k in 0 until len/2){val a=start+k;val b=a+len/2;val r=re[b]*wr-im[b]*wi;val m=re[b]*wi+im[b]*wr
     re[b]=re[a]-r;im[b]=im[a]-m;re[a]+=r;im[a]+=m
     val next=wr*cr-wi*ci;wi=wr*ci+wi*cr;wr=next
    }
   };len*=2
  }
 }
 private data class SourceInfo(val channels:Int,val offset:Long,val frames:Int,val bits:Int,val floating:Boolean=false){val sampleBytes get()=bits/8;val frameBytes get()=channels*sampleBytes}
 private fun source(file:File):SourceInfo{
  val pcm=runCatching{Wav.info(file)}.getOrNull()
  if(pcm!=null)return SourceInfo(pcm.channels,pcm.offset,pcm.frames,pcm.bits)
  return RandomAccessFile(file,"r").use{f->
   fun ascii(n:Int)=ByteArray(n).also{f.readFully(it)}.toString(Charsets.US_ASCII)
   fun u16()=f.readUnsignedByte() or (f.readUnsignedByte() shl 8)
   fun u32()=u16().toLong() or (u16().toLong() shl 16)
   require(ascii(4)=="RIFF"&&u32()==f.length()-8&&ascii(4)=="WAVE"&&ascii(4)=="fmt "&&u32()==18L)
   require(u16()==3&&u16()==2&&u32()==48000L&&u32()==384000L&&u16()==8&&u16()==32&&u16()==0)
   require(ascii(4)=="fact"&&u32()==4L);val frames=u32();require(frames in 1L..Wav.MAX_FRAMES.toLong())
   require(ascii(4)=="data"&&u32()==frames*8&&f.length()==58+frames*8)
   SourceInfo(2,58L,frames.toInt(),32,true)
  }
 }
 fun analyze(file:File):JSONObject {
  val info=source(file)
  val channels=info.channels
  val loudness=OfflineLoudness(channels)
  val prev=DoubleArray(channels);val prev2=DoubleArray(channels)
  val run=IntArray(channels);val longest=IntArray(channels)
  val sum=DoubleArray(channels);val sq=DoubleArray(channels);val peak=DoubleArray(channels)
  val clip=LongArray(channels);val impulses=LongArray(channels)
  val zeroRuns=LongArray(channels)
  // PCM24 lattice evidence, not ADC bit depth or ENOB. Ignore zeros.
  val nonzero=LongArray(channels);val off16=LongArray(channels)
  val bands=DoubleArray(edges.size-1);val re=DoubleArray(N);val im=DoubleArray(N)
  val hann=DoubleArray(N){0.5-0.5*cos(2*PI*it/(N-1))}
  val windows=ArrayList<Double>();var windowSq=0.0;var windowFrames=0
  var frames=0;var spectra=0;val stride=max(1,ceil(info.frames.toDouble()/N/2048).toInt())
  RandomAccessFile(file,"r").use{f->
   f.seek(info.offset);val raw=ByteArray(N*info.frameBytes)
   while(frames<info.frames){
    val n=min(N,info.frames-frames);f.readFully(raw,0,n*info.frameBytes)
    val spectral=n==N&&(frames/N)%stride==0
    if(spectral){re.fill(0.0);im.fill(0.0)}
    for(i in 0 until n){
     var mono=0.0
     for(c in 0 until channels){
      val at=i*info.frameBytes+c*info.sampleBytes
      val v=if(info.floating)Float.fromBits((raw[at].toInt() and 255) or ((raw[at+1].toInt() and 255) shl 8) or ((raw[at+2].toInt() and 255) shl 16) or (raw[at+3].toInt() shl 24)).toDouble() else PcmSamples.read(raw,at,info.bits).toDouble()/32768.0
      if(info.bits==24&&!info.floating&&v!=0.0){nonzero[c]++;if((raw[at].toInt() and 255)!=0)off16[c]++}
      require(v.isFinite()){"Amostra inválida na análise"}
      loudness.sample(c,v)
      val a=abs(v);sum[c]+=v;sq[c]+=v*v;peak[c]=max(peak[c],a);mono+=v
      if(if(info.floating)abs(v)>=1.0 else v<=-1.0||v>=1.0-1.0/(if(info.bits==24)8388608.0 else 32768.0))clip[c]++
      if(v==0.0){run[c]++;longest[c]=max(longest[c],run[c]);if(run[c]==240)zeroRuns[c]++}else run[c]=0
      // Isolated impulse candidate; legitimate transients may also match.
      if(frames+i>=2&&abs(prev[c]-prev2[c])>0.20&&abs(prev[c]-v)>0.20&&abs(v-prev2[c])<0.035)impulses[c]++
      prev2[c]=prev[c];prev[c]=v
      windowSq+=v*v
     }
     loudness.frame()
     windowFrames++
     if(windowFrames==4800){windows.add(sqrt(windowSq/(windowFrames*channels)));windowSq=0.0;windowFrames=0}
     if(spectral)re[i]=mono/channels*hann[i]
    }
    if(spectral){
     fft(re,im)
     for(k in 1..N/2){val hz=k*Wav.RATE.toDouble()/N;val b=(0 until edges.size-1).firstOrNull{hz>=edges[it]&&hz<edges[it+1]}?:continue;bands[b]+=re[k]*re[k]+im[k]*im[k]}
     spectra++
    }
    frames+=n
   }
  }
  if(windowFrames>0)windows.add(sqrt(windowSq/(windowFrames*channels)))
  val sorted=windows.sorted();val quiet=sorted[(sorted.lastIndex*0.1).toInt()];val loud=sorted[(sorted.lastIndex*0.9).toInt()]
  val perChannel=JSONArray()
  for(c in 0 until channels)perChannel.put(JSONObject().put("channel",c+1).put("peak_dbfs",number(db(peak[c]))).put("rms_dbfs",number(db(sqrt(sq[c]/frames)))).put("dc_offset",sum[c]/frames).put("clipped_samples",clip[c]).put("crest_factor_db",number(if(sq[c]>0)db(peak[c]/sqrt(sq[c]/frames))else null)).put("isolated_impulse_candidates",impulses[c]).put("zero_runs_at_least_5ms",zeroRuns[c]).put("longest_zero_run_frames",longest[c]).put("pcm24_nonzero_samples",if(info.bits==24)nonzero[c] else JSONObject.NULL).put("pcm24_off_pcm16_grid_samples",if(info.bits==24)off16[c] else JSONObject.NULL).put("pcm24_consistent_with_pcm16_grid",if(info.bits==24&&nonzero[c]>0)off16[c]==0L else JSONObject.NULL))
  val total=bands.sum();val spectrum=JSONArray()
  for(i in bands.indices)spectrum.put(JSONObject().put("from_hz",edges[i]).put("to_hz",min(edges[i+1],24000)).put("relative_energy",if(total>0)bands[i]/total else JSONObject.NULL))
  return JSONObject().put("schema",1).put("sha256",sha(file)).put("bytes",file.length()).put("frames",frames).put("sample_rate",Wav.RATE).put("bits",info.bits).put("format",if(info.floating)"IEEE_FLOAT"else "PCM_INTEGER").put("channels",perChannel).put("quiet_window_p10_dbfs",number(db(quiet))).put("loud_window_p90_dbfs",number(db(loud))).put("window_level_spread_db",number(if(quiet>0&&loud>0)db(loud/quiet)else null)).put("spectral_windows",spectra).put("spectrum_bin_hz",Wav.RATE.toDouble()/N).put("mono_band_energy",spectrum).put("integrated_lufs",number(loudness.integrated())).put("true_peak_estimate_dbtp",number(loudness.truePeakEstimate())).put("loudness_method","BS.1770 48 kHz mono/stereo gating, not externally certified").put("limitations","PCM24 grid alignment is evidence of sample quantization only, not proof of ADC resolution; quiet-window level is not calibrated noise floor; level spread is not SNR; zero runs and impulses are candidates, not proof of transport loss. Mono spectrum may cancel stereo signals. True peak is estimated by 4x interpolation; LUFS/true peak require reference-vector validation. Float samples at or above full scale indicate output headroom risk, not necessarily clipping in Float32. Not THD or AGC detection.")
 }
}
