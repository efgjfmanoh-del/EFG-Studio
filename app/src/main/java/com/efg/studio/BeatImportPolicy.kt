package com.efg.studio

/** An explicit Beat/Instrumental import may pre-set musical metadata.
 * Inconclusive estimates preserve the existing value; the note makes the fallback visible. */
object BeatImportPolicy{
 data class Settings(val bpm:Int,val exactBpm:Double,val key:String,val note:String)
 fun isBeatPreset(name:String)=name.trim().equals("Beat",true)||name.trim().equals("Instrumental",true)
 fun resolve(bpm:Int,exactBpm:Double,key:String,result:BeatIntelligence.Result?):Settings{
  val detectedBpm=result?.bpm?.takeIf{it in 20..300}
  val detectedKey=result?.key?.takeIf{it.isNotBlank()}
  val detectedExact=result?.exactBpm?.takeIf{detectedBpm!=null&&it.isFinite()&&it in 20.0..300.0}?:detectedBpm?.toDouble()
  val next=detectedBpm?:bpm
  val nextKey=detectedKey?:key
  val tempo=detectedBpm?.let{"$it BPM estimado"}?:"BPM inconclusivo; mantido $bpm"
  val tonality=detectedKey?.let{"Tom estimado: $it"}?:"Tom inconclusivo; mantido $key"
  return Settings(next,detectedExact?:exactBpm,nextKey,"Autoanálise: $tempo · $tonality")
 }
}
