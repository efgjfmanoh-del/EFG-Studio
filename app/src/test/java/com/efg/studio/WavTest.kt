package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import java.io.*
class WavTest {
 @Test fun panAndHeader(){
  val dir=kotlin.io.path.createTempDirectory().toFile()
  try {
   val a=File(dir,"a.wav");val out=File(dir,"out.wav")
   RandomAccessFile(a,"rw").use { Wav.header(it,1,2);it.write(byteArrayOf(0x10,0x27,0x10,0x27)) }
   Wav.mix(listOf(Wav.Track(a,1f,-1f)),out)
   assertEquals(2,Wav.info(out).channels);assertEquals(2,Wav.info(out).frames)
   assertArrayEquals(byteArrayOf(0x10,0x27,0,0,0x10,0x27,0,0),out.readBytes().copyOfRange(44,52))
  }finally{dir.deleteRecursively()}
 }
 @Test(expected=IllegalArgumentException::class) fun rejectsInvalid(){
  val f=File.createTempFile("bad",".wav");try{f.writeText("invalid wav");Wav.info(f)}finally{f.delete()}
 }
}
