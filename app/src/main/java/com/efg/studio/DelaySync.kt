package com.efg.studio
/** MS stored in a; sync division in extra2. Project tempo resolves on each snapshot. */
object DelaySync {
 val labels=listOf("MS","1/4","1/8","1/16","1/8 pont.","1/8 terc.","1/2")
 private val beats=listOf(0.0,1.0,.5,.25,.75,1.0/3,2.0)
 fun mode(slot:Inserts.Slot)=if(slot.kind==Inserts.Kind.DELAY&&slot.extra2.isFinite())slot.extra2.toInt().coerceIn(0,labels.lastIndex)else 0
 fun millis(mode:Int,bpm:Number):Float?{
  if(mode !in 1..beats.lastIndex)return null
  val tempo=bpm.toDouble().takeIf{it.isFinite()&&it in 20.0..300.0}?:return null
  return (60000.0/tempo*beats[mode]).toFloat()
 }
 fun resolve(slot:Inserts.Slot,bpm:Number):Inserts.Slot{
  val m=mode(slot);if(m==0)return slot
  return slot.copy(a=millis(m,bpm)?:slot.a.coerceIn(10f,2000f))
 }
 fun slots(slots:List<Inserts.Slot>,bpm:Number)=slots.map{resolve(it,bpm)}
 fun rack(rack:MixRack.State,bpm:Number)=rack.copy(channels=rack.channels.map{it.copy(inserts=slots(it.inserts,bpm))})
}
