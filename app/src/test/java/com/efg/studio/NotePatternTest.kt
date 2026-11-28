package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.File
class NotePatternTest{
 @Test fun pitchedNotesPersistAndRender(){
  val notes=List(12){k->List(16){s->if(k==9&&s==0)100 else 0}}
  val state=NotePattern.State(notes,4,1,.2f,1)
  assertEquals(state,NotePattern.decode(state.encode()))
  assertEquals(440.0,NotePattern.hz(4,9),.001)
  val f=File.createTempFile("notes",".wav")
  try{NotePattern.render(state,120,f);assertEquals(96000,Wav.info(f).frames);assertTrue(Wav.peaks(f).maxOrNull()!!>.1f)}finally{f.delete()}
 }
}
