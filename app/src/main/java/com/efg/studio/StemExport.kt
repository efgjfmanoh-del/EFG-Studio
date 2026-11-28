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
  try{ZipOutputStream(BufferedOutputStream(out.outputStream())).use{zip->
   zip.putNextEntry(ZipEntry("LEIA-ME.txt"));zip.write("EFG Studio: stems WAV PCM16 48 kHz, alinhados ao tempo zero, mesma duração, ganho e fades do clipe; sem fader, pan, mute/solo, inserts ou efeitos de bus. Não equivalem ao master processado.\n".toByteArray());zip.closeEntry()
   tracks.forEachIndexed{i,t->
    val info=infos[i];val gain=ClipGain.linear(t.clipGainDb);val size=info.channels*2;val data=ByteArray(16384*size)
    RandomAccessFile(work,"rw").use{dst->
     dst.setLength(0);Wav.header(dst,info.channels,total)
     // Extend with zeros before/after clip; fill only active region.
     dst.setLength(44L+total.toLong()*size);dst.seek(44L+t.start.toLong()*size)
     RandomAccessFile(t.file,"r").use{src->
      src.seek(info.offset+t.trimIn.toLong()*size);var pos=0
      while(pos<lengths[i]){
       val n=min(16384,lengths[i]-pos);src.readFully(data,0,n*size)
       for(j in 0 until n){val g=gain*t.envelope.gainAt(t.trimIn+pos+j)
        for(ch in 0 until info.channels){val p=j*size+ch*2;val v=((data[p].toInt() and 255) or (data[p+1].toInt() shl 8)).toShort().toInt();val x=(v*g).roundToInt().coerceIn(-32768,32767);data[p]=x.toByte();data[p+1]=(x shr 8).toByte()}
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
