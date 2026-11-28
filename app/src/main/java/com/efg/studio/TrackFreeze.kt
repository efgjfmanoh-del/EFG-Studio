package com.efg.studio
import java.io.File

/** Render clip and its own FX before fader/bus. Refuse saturated PCM or truncated tails. */
object TrackFreeze {
 fun render(track:Wav.Track,dest:File,maxFrames:Int):Int{
  require(track.file.canonicalFile!=dest.canonicalFile)
  val n=Wav.clipLength(Wav.info(track.file).frames,track.trimIn,track.trimOut)
  val expected=n.toLong()+FxSuite.tailFrames(track.inserts)
  require(expected<=maxFrames&&expected<=Wav.MAX_FRAMES){"Cauda ultrapassa o limite da sessão"}
  try{
   Wav.mix(listOf(track.copy(gain=1f,pan=0f,start=0,sidechain=-1,duck=0f)),dest)
   val frames=Wav.info(dest).frames
   require(frames.toLong()==expected){"Duração inesperada"}
   require(ClipGain.peak(dest,0,0)<32764){"Render saturado; reduza o ganho antes de congelar"}
   return frames
  }catch(e:Exception){dest.delete();throw e}
 }
}
