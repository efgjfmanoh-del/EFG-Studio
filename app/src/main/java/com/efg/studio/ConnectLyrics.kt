package com.efg.studio
import org.json.JSONObject
import org.json.JSONArray
import kotlin.math.roundToInt

/** Canonical indices refer to physical zero-based lines, including section headings and blanks. */
object ConnectLyrics {
 data class Line(val index:Int,val number:Int,val text:String,val section:String,val header:Boolean=false)
 data class Span(val line:Int,val start:Int,val end:Int?,val locked:Boolean=false)
 data class Word(val line:Int,val word:Int,val start:Int,val end:Int?,val text:String)
 data class Placement(val label:String,val first:Int,val last:Int,val start:Int,val locked:Boolean,val confirmed:Boolean)
 data class Model(val lines:List<Line>,val spans:List<Span>,val words:List<Word>,val placements:List<Placement>){
  fun activeWord(ms:Int):Word?=words.filter{it.start<=ms&&it.end!=null&&ms<it.end}.maxByOrNull{it.start}
  fun activeLine(ms:Int):Int?=spans.firstOrNull{it.end!=null&&ms>=it.start&&ms<it.end}?.line?:activeWord(ms)?.line
  fun start(line:Int):Int?=spans.firstOrNull{it.line==line}?.start?:words.filter{it.line==line}.minOfOrNull{it.start}
 }
 private val heading=Regex("^\\[.*\\]$")
 fun lines(text:String):List<Line>{var section="Letra livre";var number=0
  return text.split('\n').mapIndexedNotNull{i,raw->val t=raw.trim();when{heading.matches(t)->{section=t.substring(1,t.length-1);Line(i,0,raw,section,true)};t.isEmpty()->null;else->Line(i,++number,raw,section)}}}
 fun canonical(text:String):String=text.split('\n').joinToString("\n"){val t=it.trim();if(t.startsWith("{")&&t.endsWith("}")&&t.length>2)"["+t.substring(1,t.length-1)+"]"else it}
 fun importMarked(raw:String):Pair<String,String>{
  val out=ArrayList<String>();var title="";var seq=0
  val kinds=mapOf("verso" to "Verso","refrão" to "Refrão","refrao" to "Refrão","intro" to "Intro","pré-refrão" to "Pré-refrão","pre-refrão" to "Pré-refrão","pre-refrao" to "Pré-refrão","ponte" to "Ponte","outro" to "Outro","final" to "Outro")
  for(line in raw.replace("\r\n","\n").replace("\r","\n").split('\n')){val t=line.trim();if(t.length>2&&t.first()=='\\'&&t.last()=='\\'&&!t.substring(1,t.length-1).contains('\\')){val next=t.substring(1,t.length-1).trim();require(title.isEmpty()||title==next){"Informe somente um tema"};title=next;continue}
   if(t.startsWith("{")&&t.endsWith("}")){val name=t.substring(1,t.length-1).trim();val match=Regex("^(.+?)(?:\\s+(\\d+))?$").matchEntire(name)?:error("Estrutura inválida");val kind=kinds[match.groupValues[1].lowercase()]?:error("Estrutura desconhecida: "+name);val label=if(kind=="Verso"){val n=match.groupValues[2].takeIf{it.isNotEmpty()}?.toIntOrNull()?:seq+1;require(n in 1..999);seq=maxOf(seq,n);"Verso "+n}else kind;out.add("["+label+"]")}else out.add(line)
  };val text=out.joinToString("\n").trim('\n');require(lines(text).any{!it.header}&&text.length<=100000&&title.length<=200);return text to title
 }
 private fun time(o:JSONObject,k:String,d:Double,allowEnd:Boolean=false):Int {val v=o.getDouble(k);require(v.isFinite()&&v>=0&&(if(allowEnd)v<=d else v<d)){"Horário inválido: "+k};return (v*1000).roundToInt()}
 private fun end(o:JSONObject,d:Double,start:Int):Int?=if(o.isNull("endSeconds"))null else time(o,"endSeconds",d,true).also{require(it>start)}
 private fun array(o:JSONObject,k:String,max:Int=100000):List<JSONObject>{if(o.isNull(k))return emptyList();val a=o.getJSONArray(k);require(a.length()<=max);return (0 until a.length()).map{a.getJSONObject(it)}}
 private fun range(text:List<String>,r:JSONObject):Pair<Int,Int>{val a=r.getInt("firstLine");val b=r.getInt("lastLine");require(a>=0&&b>=a&&b<text.size&&text.subList(a,b+1).joinToString("\n")==r.getString("text")){"Vínculo de letra inválido"};return a to b}
 fun parse(o:JSONObject):Model{
  val text=o.getString("freeLyrics");val raw=text.split('\n');val lines=lines(text);val byLine=lines.filter{!it.header}.associateBy{it.index};val d=o.getJSONObject("music").getDouble("durationSeconds")
  val spans=ArrayList<Span>();val seen=HashSet<Int>()
  fun line(q:JSONObject):Int {val n=q.getInt("line");require(byLine[n]?.text==q.getString("text")){"Referência de linha inválida"};return n}
  for(q in array(o,"vocalLines")){val n=line(q);require(seen.add(n));val start=time(q,"startSeconds",d);require(q.getString("source") in listOf("manual","voice"));spans.add(Span(n,start,end(q,d,start)?:error("Intervalo vocal incompleto"),q.getBoolean("locked")))}
  val complete=spans.sortedBy{it.start};require(complete.zipWithNext().all{(a,b)->a.end!!<=b.start}){"Intervalos vocais sobrepostos"}
  for(q in array(o,"lineStarts")){val n=line(q);require(seen.add(n));spans.add(Span(n,time(q,"startSeconds",d),null))}
  val keys=HashSet<Pair<Int,Int>>();val words=array(o,"wordTimings").map{q->val n=q.getInt("line");val i=q.getInt("word");val line=byLine[n]?.text?:error("Linha de palavra inválida");val tokens=Regex("\\S+").findAll(line).map{it.value}.toList()
   require(q.getString("lineText")==line&&tokens.getOrNull(i)==q.getString("text")&&keys.add(n to i));require(q.getString("source") in listOf("manual","recognition"))
   if(!q.isNull("confidence")){val c=q.getDouble("confidence");require(c.isFinite()&&c in 0.0..1.0)}
   val t=time(q,"startSeconds",d);Word(n,i,t,end(q,d,t),tokens[i])}
  val blockKeys=HashSet<String>();val blocks=array(o,"blockPlacements",2000).map{q->val (a,b)=range(raw,q.getJSONObject("lyricRange"));val label=q.getString("label");require(q.getString("key")=="$a:$b"&&blockKeys.add(q.getString("key"))&&label.isNotBlank());Placement(label,a,b,time(q,"startSeconds",d),q.getBoolean("locked"),q.getBoolean("confirmed"))}
  // Invalid optional marker ranges are not attached to a line; original stays intact for reconciliation.
  return Model(lines,spans,words,blocks)
 }
 /** Preserve absolute clocks and locked blocks for a same-line correction. Changed tokens lose timing,
  * unchanged tokens at the same index retain exact times; original manifest remains archived. */
 fun editLine(raw:String,index:Int,value:String):String{
  val o=JSONObject(raw);val text=o.getString("freeLyrics");val rows=text.split('\n').toMutableList()
  require(lines(text).any{it.index==index&&!it.header}&&value.isNotBlank()&&!value.contains('\n')&&!value.contains('\r')&&!heading.matches(value.trim()))
  val before=Regex("\\S+").findAll(rows[index]).map{it.value}.toList();val after=Regex("\\S+").findAll(value).map{it.value}.toList()
  rows[index]=value;val next=rows.joinToString("\n");o.put("freeLyrics",next)
  for(k in listOf("vocalLines","lineStarts"))for(q in array(o,k))if(q.getInt("line")==index)q.put("text",value)
  val words=JSONArray();for(q in array(o,"wordTimings")){if(q.getInt("line")!=index)words.put(q)else{val i=q.getInt("word");if(before.getOrNull(i)==after.getOrNull(i)&&after.getOrNull(i)!=null){q.put("lineText",value);words.put(q)}}};o.put("wordTimings",words)
  for(k in listOf("markers","blockPlacements"))for(q in array(o,k)){val r=q.optJSONObject("lyricRange")?:continue;val a=r.optInt("firstLine",-1);val b=r.optInt("lastLine",-1);if(a>=0&&b<rows.size&&index in a..b&&r.optString("text")==text.split('\n').subList(a,b+1).joinToString("\n"))r.put("text",rows.subList(a,b+1).joinToString("\n"))}
  // Preserve the source grid and its original bar text. freeLyrics is authoritative.
  parse(o);return o.toString()
 }
 fun setStart(raw:String,index:Int,ms:Int):String{
  val o=JSONObject(raw);val model=parse(o);val line=model.lines.firstOrNull{it.index==index&&!it.header}?:error("Linha inválida")
  require(model.spans.none{it.line==index&&it.end!=null}){"Intervalo confirmado: ajuste no LyricLab"}
  val list=JSONArray();for(q in array(o,"lineStarts"))if(q.getInt("line")!=index)list.put(q)
  list.put(JSONObject().put("line",index).put("text",line.text).put("startSeconds",ms/1000.0));o.put("lineStarts",list);parse(o);return o.toString()
 }
}
