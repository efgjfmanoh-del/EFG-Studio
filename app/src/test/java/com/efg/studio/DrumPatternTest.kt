package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
class DrumPatternTest{
 @Test fun generatedPcmHasMusicalLength(){
  val f=File.createTempFile("drum-pattern",".wav")
  try{
   val p=List(4){v->List(16){s->v==0&&s==0}}
   DrumPattern.render(p,120,2,f)
   assertEquals(192000,Wav.info(f).frames);assertTrue(ClipGain.peak(f,0,0)>1000)
   val first=f.readBytes();DrumPattern.render(p,120,2,f);assertArrayEquals(first,f.readBytes())
  }finally{f.delete()}
 }
}
