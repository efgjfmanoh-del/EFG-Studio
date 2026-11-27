package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.*
class SessionTest {
 @Test fun independentOffsetAndPeaks(){
  val dir=kotlin.io.path.createTempDirectory().toFile()
  try{val a=File(dir,"a.wav");val b=File(dir,"b.wav");val o=File(dir,"out.wav")
   for(f in listOf(a,b))RandomAccessFile(f,"rw").use{Wav.header(it,1,2);it.write(byteArrayOf(0x10,0x27,0x10,0x27))}
   Wav.mix(listOf(Wav.Track(a,1f,-1f),Wav.Track(b,1f,1f,2)),o)
   assertEquals(4,Wav.info(o).frames)
   assertArrayEquals(byteArrayOf(0x10,0x27,0,0,0x10,0x27,0,0,0,0,0x10,0x27,0,0,0x10,0x27),o.readBytes().copyOfRange(44,60))
   assertTrue(Wav.peaks(a,2).all{it>.3f})
   Wav.mix(listOf(Wav.Track(a,1f,0f,highPass=true,drive=.6f)),o)
   assertFalse(o.readBytes().copyOfRange(44,48).contentEquals(byteArrayOf(0x10,0x27,0x10,0x27)))
  }finally{dir.deleteRecursively()}
 }
}
