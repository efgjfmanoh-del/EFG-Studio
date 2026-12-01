package com.efg.studio
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.*

/** Aligned dry stems, after clip gain/fades but BEFORE track/mixer FX, pan or fader. */
object StemExport{
 fun render(tracks:List<Wav.Track>,out:File,work:File){
  require(tracks.isNotEmpty()&&tracks.size<=32)
  val infos=tracks.map{Wav.info(it.file)}
  val lengths=tracks.indices.map{Wav.clipLength(infos[it].frames,tracks[it].trimIn,tracks[it].trimOut)}
  val total=tracks.indices.maxOf{tracks[it].start.toLong()+lengths[it]}.also{require(it in 1..Wav.MAX_FRAMES.toLong())}.toInt()
  require(out.canonicalFile!=work.canonicalFile&&tracks.none{it.file.canonicalFile==out.canonicalFile||it.file.canonicalFile==work.canonicalFile})
  val scratch=infos.maxOf{total.toLong()*it.frameBytes+45L};val archiveBudget=infos.sumOf{total.toLong()*it.frameBytes+45L}+1048576L
  require((work.parentFile?:File(".")).usableSpace>=scratch+archiveBudget+Wav.STORAGE_RESERVE){"Espaço insuficiente para stems"}
  try{ZipOutputStream(BufferedOutputStream(out.outputStream())).use{zip->
   zip.putNextEntry(ZipEntry("LEIA-ME.txt"));zip.write("EFG Studio: stems WAV PCM16/24 48 kHz (resolução da fonte), alinhados ao tempo zero, mesma duração, ganho e fades do clipe; sem fader, pan, mute/solo, inserts ou efeitos de bus. Não equivalem ao master processado.\n".toByteArray());zip.closeEntry()
   tracks.forEachIndexed{i,t->
    val info=infos[i];val gain=ClipGain.linear(t.clipGainDb);val size=info.frameBytes;val data=ByteArray(16384*size)
    RandomAccessFile(work,"rw").use{dst->
     dst.setLength(0);Wav.header(dst,info.channels,total,info.bits)
     // Extend with zeros before/after clip; fill only active region.
     dst.setLength(44L+total.toLong()*size+((total.toLong()*size) and 1L));dst.seek(44L+t.start.toLong()*size)
     RandomAccessFile(t.file,"r").use{src->
      src.seek(info.offset+t.trimIn.toLong()*size);var pos=0
      while(pos<lengths[i]){
       val n=min(16384,lengths[i]-pos);src.readFully(data,0,n*size)
       for(j in 0 until n){val g=gain*t.envelope.gainAt(t.trimIn+pos+j)
        for(ch in 0 until info.channels){val p=j*size+ch*info.sampleBytes;PcmSamples.write(data,p,PcmSamples.read(data,p,info.bits)*g,info.bits)}
       };dst.write(data,0,n*size);pos+=n
      }
     }
    }
    val safe=t.id.replace(Regex("[^a-zA-Z0-9_-]"),"_").take(40)
    zip.putNextEntry(ZipEntry(String.format(java.util.Locale.ROOT,"%02d-%s.wav",i+1,safe.ifBlank{"pista"})));work.inputStream().use{it.copyTo(zip)};zip.closeEntry()
   }
  }}catch(e:Exception){out.delete();throw e}finally{work.delete()}
 }
}
