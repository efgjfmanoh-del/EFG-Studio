package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
class ClipEnvelopeTest{
 @Test fun sourceRelativeFades(){
  val e=ClipEnvelope().withIn(100,1000,10).withOut(1100,1000,10)
  assertEquals(0f,e.gainAt(100),0f);assertEquals(.5f,e.gainAt(340),.001f)
  assertEquals(0f,e.gainAt(1099),0f);assertEquals(.5f,e.gainAt(859),.001f)
  assertEquals(1f,ClipEnvelope().gainAt(0),0f)
 }
 @Test fun offlineRenderUsesSameEnvelope(){
  val f=File.createTempFile("fade-source",".wav");val out=File.createTempFile("fade-mix",".wav")
  try{
   RandomAccessFile(f,"rw").use{r->Wav.header(r,1,480);repeat(480){r.write(1000 and 255);r.write(1000 shr 8)}}
   val bytes=f.readBytes()
   Wav.mix(listOf(Wav.Track(f,1f,0f,envelope=ClipEnvelope().withIn(0,480,10))),out)
   RandomAccessFile(out,"r").use{r->r.seek(Wav.info(out).offset+240*4);assertEquals(500,r.readUnsignedByte() or (r.readUnsignedByte() shl 8))}
   assertArrayEquals(bytes,f.readBytes())
  }finally{f.delete();out.delete()}
 }
}
