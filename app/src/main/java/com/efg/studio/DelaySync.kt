package com.efg.studio

/** Persistent note division in Delay.extra2; resolve once per session snapshot or export. */
object DelaySync {
 val labels=listOf("Livre","1/4","1/8","1/16","1/8 pont.","1/8 terc.","1/2")
 private val beats=listOf(0f,1f,.5f,.25f,.75f,1f/3f,2f)
 fun mode(slot:Inserts.Slot)=if(slot.kind==Inserts.Kind.DELAY&&slot.extra2.isFinite())slot.extra2.toInt().coerceIn(0,labels.lastIndex)else 0
 fun millis(mode:Int,bpm:Int):Float? {
  if(mode !in 1..beats.lastIndex)return null
  return (60000f/bpm.coerceIn(20,300)*beats[mode]).takeIf{it in 10f..2000f}
 }
 fun resolve(slot:Inserts.Slot,bpm:Int):Inserts.Slot {
  val m=mode(slot);if(m==0)return slot
  // Keep a stable bounded delay if the chosen division exceeds the available 2s buffer.
  return slot.copy(a=millis(m,bpm)?:2000f)
 }
 fun slots(slots:List<Inserts.Slot>,bpm:Int)=slots.map{resolve(it,bpm)}
 fun rack(rack:MixRack.State,bpm:Int)=rack.copy(channels=rack.channels.map{it.copy(inserts=slots(it.inserts,bpm))})
}
