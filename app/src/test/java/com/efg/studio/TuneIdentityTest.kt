package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
class TuneIdentityTest{
 @Test fun noteExclusionChangesActualTargetAndCannotRemoveLast(){
  val base=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(c=0f,b=TuneCorrection.Scale.CHROMATIC.ordinal.toFloat())
  val edited=TuneInsert.toggleNote(base,base,0)
  assertEquals(1,edited.tuneExcluded)
  assertNotEquals(60,TuneCorrection.targetMidi(60.1,TuneInsert.settings(edited)))
  var slot=base
  for(pc in 0..11)slot=TuneInsert.toggleNote(slot,slot,pc)
  assertEquals(1,TuneCorrection.activeSteps(TuneInsert.settings(slot)).size)
 }
 @Test fun savedFieldsRoundTripAndLegacyDefaults(){
  val slot=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(tuneExcluded=5,tuneHumanize=.3f,tuneExpression=.6f)
  val encoded=JSONObject().put("inserts",FxSlotCodec.encodeSlots(listOf(slot)))
  assertEquals(slot,FxSlotCodec.decodeSlots(encoded)!!.single())
  val legacy=JSONObject("""{"inserts":[{"id":"t","kind":"TUNE"}]}""")
  val old=FxSlotCodec.decodeSlots(legacy)!!.single()
  assertEquals(0,old.tuneExcluded);assertEquals(0f,old.tuneHumanize,0f);assertEquals(0f,old.tuneExpression,0f)
 }
 @Test fun soundControlsHaveDistinctEffects(){
  assertEquals(.8,TuneInsert.correction(.8,1f,0f),.00001)
  assertTrue(TuneInsert.correction(.8,1f,1f)<.8)
  assertEquals(5f,TuneInsert.response(5f,1f,0),0f)
  assertEquals(105f,TuneInsert.response(5f,1f,21600),0f)
  val slot=TuneInsert.character(Inserts.newSlot("t",Inserts.Kind.TUNE).copy(tuneHumanize=1f,tuneExpression=1f),TuneInsert.Character.HARD)
  assertEquals(0f,slot.tuneHumanize,0f);assertEquals(0f,slot.tuneExpression,0f)
 }
}
