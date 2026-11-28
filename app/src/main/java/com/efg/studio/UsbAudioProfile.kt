package com.efg.studio

/** USB identity is separate from the Android audio route. Never guess among multiple devices. */
object UsbAudioProfile {
 const val FAST_TRACK_VENDOR=0x0763
 const val FAST_TRACK_PRODUCT=0x2024
 data class Hardware(val vendor:Int,val product:Int,val name:String,val audio:Boolean){
  val fastTrack get()=vendor==FAST_TRACK_VENDOR&&product==FAST_TRACK_PRODUCT
  val label get()=if(fastTrack)"M-Audio Fast Track II" else name.ifBlank{"Dispositivo USB"}
  val id get()="%04X:%04X".format(java.util.Locale.ROOT,vendor,product)
 }
 enum class Match { ABSENT, WAITING, AMBIGUOUS, UNIQUE }
 fun automatic(hardware:List<Hardware>,routes:Int):Match{
  val known=hardware.count{it.audio||it.fastTrack}
  return when{known>1||routes>1->Match.AMBIGUOUS;routes==1->Match.UNIQUE;known==1->Match.WAITING;else->Match.ABSENT}
 }
 fun match(hardware:List<Hardware>,routes:Int):Match{
  val fast=hardware.count{it.fastTrack}
  if(fast==0)return Match.ABSENT
  if(fast!=1||hardware.count{it.audio||it.fastTrack}!=1||routes>1)return Match.AMBIGUOUS
  return if(routes==1)Match.UNIQUE else Match.WAITING
 }
}
