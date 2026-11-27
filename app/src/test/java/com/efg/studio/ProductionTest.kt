package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import java.io.*
import kotlin.math.*
class ProductionTest {
 private fun sample(f:File,frame:Int,ch:Int=0)=RandomAccessFile(f,"r").use{r->r.seek(44L+frame*4L+ch*2);(r.readUnsignedByte() or (r.readUnsignedByte() shl 8)).toShort().toInt()}
 private fun wave(f:File,n:Int,v:(Int)->Int){RandomAccessFile(f,"rw").use{r->Wav.header(r,1,n);repeat(n){val a=v(it);r.write(a and 255);r.write((a shr 8) and 255)}}}
 @Test fun trimsAndOffset(){val d=kotlin.io.path.createTempDirectory().toFile();try{
  val a=File(d,"a.wav");val o=File(d,"o.wav");wave(a,10){it*1000}
  Wav.mix(listOf(Wav.Track(a,1f,0f,start=2,trimIn=2,trimOut=3)),o)
  assertEquals(7,Wav.info(o).frames);assertEquals(0,sample(o,1));assertEquals(2000,sample(o,2));assertEquals(6000,sample(o,6))
 }finally{d.deleteRecursively()}}
 @Test fun sidechainAndMaster(){val d=kotlin.io.path.createTempDirectory().toFile();try{
  val a=File(d,"a.wav");val b=File(d,"b.wav");val o=File(d,"o.wav")
  wave(a,4800){14000};wave(b,4800){14000}
  Wav.mix(listOf(Wav.Track(a,1f,-1f,sidechain=1,duck=1f),Wav.Track(b,1f,1f)),o)
  assertTrue(sample(o,4700)<5000);assertEquals(14000,sample(o,4700,1))
  Wav.mix(listOf(Wav.Track(a,1f,0f),Wav.Track(b,1f,0f)),o,Wav.Master(true,12f,-3f))
  assertTrue(abs(sample(o,4700))<=23200)
 }finally{d.deleteRecursively()}}
}
