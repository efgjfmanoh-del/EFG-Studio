package com.efg.studio
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
class DiagnosticTrailTest {
 @Test fun privateFieldsAreExcludedAndChangesAreTracked(){
  fun state(gain:Double)=DiagnosticTrail.state(JSONArray().put(JSONObject().put("id","lane-test").put("name","private-name").put("file","secret.wav").put("gain",gain).put("inserts",JSONArray().put(JSONObject().put("kind","EQ").put("a",4)))),JSONArray(),JSONObject(),JSONObject())
  val before=state(0.5);val after=state(0.8)
  assertFalse(before.toString().contains("private-name"));assertFalse(before.toString().contains("secret.wav"));assertTrue(before.toString().contains("hasAudio"))
  val changes=DiagnosticTrail.changes(before,after);assertEquals(1,changes.size);assertTrue(changes[0].second!!.contains("0.5"));assertTrue(changes[0].third!!.contains("0.8"));assertTrue(DiagnosticTrail.changes(after,after).isEmpty())
 }
}
