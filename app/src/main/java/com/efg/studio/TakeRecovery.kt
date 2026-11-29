package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import java.io.OutputStream

/** Export interrupted takes without modifying original bytes or project metadata. */
internal object TakeRecovery{
 private val pattern=Regex("take-[0-9a-fA-F-]{36}\\.wav\\.part")
 data class Entry(val file:File,val bits:Int,val frames:Int)
 fun list(root:File):List<Entry> = root.listFiles().orEmpty().filter{pattern.matches(it.name)&&it.isFile}
  .mapNotNull{runCatching{inspect(root,it)}.getOrNull()}.sortedByDescending{it.file.lastModified()}
 private fun inspect(root:File,file:File):Entry{
  require(pattern.matches(file.name)&&file.canonicalFile.parentFile==root.canonicalFile)
  RandomAccessFile(file,"r").use{f->
   require(f.length()>=44)
   val h=ByteArray(44);f.readFully(h)
   fun tag(p:Int,n:Int)=String(h,p,n,Charsets.US_ASCII)
   fun u16(p:Int)=(h[p].toInt() and 255) or ((h[p+1].toInt() and 255) shl 8)
   fun u32(p:Int)=u16(p).toLong() or (u16(p+2).toLong() shl 16)
   val bits=u16(34);require(bits==16||bits==24)
   require(tag(0,4)=="RIFF"&&tag(8,8)=="WAVEfmt "&&u32(16)==16L&&u16(20)==1&&u16(22)==1&&u32(24)==Wav.RATE.toLong()&&u16(32)==bits/8&&u32(28)==Wav.RATE.toLong()*(bits/8)&&tag(36,4)=="data")
   val available=f.length()-44;val declared=u32(40)
   // A finalized header may include a padding byte; never count it as audio.
   val bytes=if(declared>0)minOf(available,declared) else available
   val frames=(bytes/(bits/8)).coerceAtMost(Wav.MAX_FRAMES.toLong()).toInt()
   require(frames>0);return Entry(file,bits,frames)
  }
 }
 fun export(root:File,file:File,temp:File,out:OutputStream){
  val e=inspect(root,file);require(temp.canonicalFile!=file.canonicalFile&&!temp.exists())
  try{
   RandomAccessFile(temp,"rw").use{dst->
    Wav.header(dst,1,e.frames,e.bits)
    RandomAccessFile(file,"r").use{src->
     src.seek(44);var remaining=e.frames.toLong()*(e.bits/8);val b=ByteArray(16384)
     while(remaining>0){val n=minOf(b.size.toLong(),remaining).toInt();src.readFully(b,0,n);dst.write(b,0,n);remaining-=n}
    };PcmSamples.pad(dst,e.frames,e.bits/8);dst.fd.sync()
   }
   temp.inputStream().use{it.copyTo(out)}
  }finally{temp.delete()}
 }
}
