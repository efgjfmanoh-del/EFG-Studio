package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
class ClipGainTest{
 @Test fun normalizationUsesTrimAndSignedPeak(){
  val f=File.createTempFile("clip-gain",".wav")
  try{
   RandomAccessFile(f,"rw").use{r->Wav.header(r,1,4);for(v in intArrayOf(32767,-8192,4096,-32768)){r.write(v and 255);r.write((v shr 8) and 255)}}
   val bytes=f.readBytes()
   assertEquals(8192,ClipGain.peak(f,1,1))
   val gain=ClipGain.normalizeDb(8192)!!
   assertEquals(-1f,20f*kotlin.math.log10(.25f*ClipGain.linear(gain)),.001f)
   assertArrayEquals(bytes,f.readBytes())
   assertNull(ClipGain.normalizeDb(0));assertEquals(36f,ClipGain.normalizeDb(1)!!,.001f)
  }finally{f.delete()}
 }
 @Test fun renderAppliesGainBeforeMixer(){
  val f=File.createTempFile("clip-source",".wav");val out=File.createTempFile("clip-out",".wav")
  try{
   RandomAccessFile(f,"rw").use{r->Wav.header(r,1,256);repeat(256){r.write(1000 and 255);r.write(1000 shr 8)}}
   Wav.mix(listOf(Wav.Track(f,.5f,0f,clipGainDb=20f*kotlin.math.log10(2f))),out)
   RandomAccessFile(out,"r").use{r->r.seek(Wav.info(out).offset);assertEquals(1000,r.readUnsignedByte() or (r.readUnsignedByte() shl 8))}
  }finally{f.delete();out.delete()}
 }
}
