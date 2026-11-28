package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.*
import java.util.zip.ZipFile
class StemExportTest{
 @Test fun alignedDryStems(){
  val src=File.createTempFile("stem-source",".wav");val zip=File.createTempFile("stem-archive",".zip");val temp=File.createTempFile("stem-work",".wav");val extract=File.createTempFile("stem-check",".wav")
  try{
   RandomAccessFile(src,"rw").use{r->Wav.header(r,1,4);repeat(4){r.write(232);r.write(3)}}
   val original=src.readBytes()
   StemExport.render(listOf(Wav.Track(src,0f,1f,start=2,id="Voz"),Wav.Track(src,1f,0f,start=10,id="Beat")),zip,temp)
   ZipFile(zip).use{z->z.getInputStream(z.getEntry("01-Voz.wav")).use{input->extract.outputStream().use{input.copyTo(it)}}}
   assertEquals(14,Wav.info(extract).frames);RandomAccessFile(extract,"r").use{r->r.seek(44);assertEquals(0,r.readUnsignedByte());r.seek(48);assertEquals(1000,r.readUnsignedByte() or (r.readUnsignedByte() shl 8))}
   assertArrayEquals(original,src.readBytes())
  }finally{src.delete();zip.delete();temp.delete();extract.delete()}
 }
}
