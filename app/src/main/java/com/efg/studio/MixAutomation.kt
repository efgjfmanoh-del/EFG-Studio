package com.efg.studio
import org.json.JSONArray
import org.json.JSONObject
/** Points in absolute project milliseconds, piecewise linear, held outside the range.
 * Empty curves preserve manual fader/pan. Values applied at transport sample positions. */
object MixAutomation{
 data class Point(val ms:Int,val value:Float)
 const val LIMIT=128
 fun valid(points:List<Point>,lo:Float,hi:Float)=points.size<=LIMIT&&points.all{it.ms in 0..(Wav.MAX_MS-1)&&it.value.isFinite()&&it.value in lo..hi}&&points.zipWithNext().all{(a,b)->a.ms<b.ms}
 fun put(points:List<Point>,point:Point):List<Point>{val next=(points.filter{it.ms!=point.ms}+point).sortedBy{it.ms};require(next.size<=LIMIT);return next}
 fun value(points:List<Point>,frame:Int,fallback:Float):Float{
  if(points.isEmpty())return fallback
  if(frame<=points.first().ms*48)return points.first().value
  if(frame>=points.last().ms*48)return points.last().value
  var a=0;var b=points.lastIndex
  while(b-a>1){val m=(a+b)/2;if(points[m].ms*48<=frame)a=m else b=m}
  val x=points[a];val y=points[b];val t=(frame-x.ms*48).toFloat()/((y.ms-x.ms)*48)
  return x.value+(y.value-x.value)*t
 }
 fun encode(points:List<Point>)=JSONArray().apply{points.forEach{put(JSONObject().put("ms",it.ms).put("v",it.value.toDouble()))}}
 fun decode(data:JSONArray?,lo:Float,hi:Float):List<Point>{
  if(data==null||data.length()>LIMIT)return emptyList()
  return runCatching{List(data.length()){i->val o=data.getJSONObject(i);Point(o.getInt("ms"),o.getDouble("v").toFloat())}.also{require(valid(it,lo,hi))}}.getOrDefault(emptyList())
 }
}
