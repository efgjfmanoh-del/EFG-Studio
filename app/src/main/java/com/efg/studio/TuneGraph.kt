package com.efg.studio
/** Note groups from reliable contiguous 25 ms F0 observations. Times relative to trim. */
object TuneGraph {
 data class Note(val firstMs:Int,val lastMs:Int,val midi:Int)
 data class Edit(val note:Note,val target:Int)
 fun notes(result:VocalPitch.Result):List<Note>{
  val out=ArrayList<Note>()
  var first=-1;var last=-1;var midi=-1;var count=0
  fun finish(){if(count>=3)out.add(Note(first,last,midi));first=-1;last=-1;midi=-1;count=0}
  for(f in result.frames){
   if(!f.hz.isFinite()||f.hz !in 75.0..850.0||!f.confidence.isFinite()||f.confidence<.78){finish();continue}
   if(count>0&&(f.ms-last!=25||f.midi!=midi))finish()
   if(count==0){first=f.ms;midi=f.midi}
   last=f.ms;count++
  }
  finish();return out
 }
 fun valid(edits:List<Edit>):Boolean{
  var end=-1
  for(e in edits){
   val n=e.note
   if(n.firstMs<25||n.firstMs%25!=0||n.lastMs%25!=0||n.lastMs-n.firstMs<50||n.lastMs>60000||n.firstMs<=end||n.midi !in 38..81||e.target !in n.midi-2..n.midi+2)return false
   end=n.lastMs
  }
  return true
 }
}
