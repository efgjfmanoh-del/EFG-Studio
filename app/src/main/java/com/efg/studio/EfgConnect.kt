package com.efg.studio
import java.io.*
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream
import org.json.JSONObject
import kotlin.math.*

/** Receiver for LyricLab EFG Connect v1; incoming files are untrusted. */
object EfgConnect {
 const val ACTION="com.efg.connect.action.IMPORT_PROJECT"
 const val MIME="application/vnd.efg.music-project+zip"
 const val MAX_BEAT=60L*1024*1024
 const val MAX_MANIFEST=2L*1024*1024
 data class Marker(val id:String,val label:String,val seconds:Double)
 data class Meta(val raw:String,val title:String,val lyrics:String,val bpm:Double,val meter:Int,val offset:Double,val duration:Double,val key:String,val transferId:String,val beatPath:String,val bytes:Long,val sha256:String,val markers:List<Marker>,val originalName:String,val projectId:String,val revisionId:String,val sourceApp:String)
 private fun finite(v:Double)=v.isFinite()
 private fun uuid(o:JSONObject,k:String):String=UUID.fromString(o.getString(k)).toString().also{require(it.equals(o.getString(k),true))}
 fun parse(raw:String):Meta{
  require(raw.toByteArray(Charsets.UTF_8).size<=MAX_MANIFEST)
  val o=JSONObject(raw)
  require(o.getString("schema")=="efg.music-project.v1"&&o.getInt("protocolVersion")==1&&o.getString("direction")=="toStudio")
  require(o.getString("sourceApp") in listOf("com.lyriclab.efg","com.lyriclab.efg.qa"))
  val transfer=uuid(o,"transferId");val project=uuid(o,"projectId");val revision=uuid(o,"revisionId")
  if(!o.isNull("parentRevisionId"))uuid(o,"parentRevisionId")
  val title=o.getString("title");require(title.isNotBlank()&&title.length<=200)
  val lyrics=o.getString("freeLyrics");require(lyrics.length<=100000)
  val music=o.getJSONObject("music");val duration=music.getDouble("durationSeconds");val bpm=music.getDouble("bpm");val offset=music.getDouble("firstBarOffsetSeconds")
  require(finite(duration)&&duration>0&&duration<=600&&finite(bpm)&&bpm in 30.0..300.0&&finite(offset)&&offset>=0&&offset<duration)
  val meter=music.getJSONObject("meter");val numerator=meter.getInt("numerator");require(numerator in 1..16&&meter.getInt("denominator")==4)
  val key=if(music.isNull("key"))"Não definida" else {
   val k=music.getJSONObject("key");val root=k.getString("root");val mode=k.getString("mode")
   require(root in listOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")&&mode in listOf("major","minor"))
   root.replace("#","♯")+(if(mode=="minor")" menor" else " maior")
  }
  val bars=o.getJSONArray("bars");require(bars.length()<=2000)
  var previous=0.0
  for(i in 0 until bars.length()){
   val v=bars.getJSONObject(i);val start=v.getDouble("startSeconds");val end=v.getDouble("endSeconds")
   require(v.getInt("bar")==i+1&&finite(start)&&finite(end)&&start>=previous-0.001&&start>=0&&end>start&&end<=duration+0.001)
   require(v.getString("text").length<=100000&&v.getString("section").length<=200)
   previous=end
  }
  val marks=o.optJSONArray("markers");val markers=ArrayList<Marker>();val ids=HashSet<String>()
  if(marks!=null){require(marks.length()<=200);var last=-1.0
   for(i in 0 until marks.length()){
    val m=marks.getJSONObject(i);val id=m.getString("id");val label=m.getString("label");val start=m.getDouble("startSeconds")
    require(id.length in 1..100&&ids.add(id)&&label.length in 1..80&&finite(start)&&start>=0&&start<=duration&&start>=last)
    if(!m.isNull("endSeconds")){val end=m.getDouble("endSeconds");require(finite(end)&&end>start&&end<=duration)}
    // Retain all raw lyric ranges; never associate text automatically.
    markers.add(Marker(id,label,start));last=start
   }
  }
  val beat=o.getJSONObject("assets").getJSONObject("beat");val path=beat.getString("path");val bytes=beat.getLong("sizeBytes");val sha=beat.getString("sha256").lowercase(java.util.Locale.ROOT)
  require(path.matches(Regex("beat/audio\\.(wav|mp3|m4a|ogg|flac|aac)"))&&bytes in 1..MAX_BEAT&&sha.matches(Regex("[a-f0-9]{64}"))&&sha.any{it!='0'})
  ConnectLyrics.parse(o)
  val name=beat.optString("originalName","Instrumental");require(name.length in 1..256)
  return Meta(raw,title,lyrics,bpm,numerator,offset,duration,key,transfer,path,bytes,sha,markers,name,project,revision,o.getString("sourceApp"))
 }
 private fun copy(input:InputStream,out:OutputStream,limit:Long,digest:MessageDigest?=null):Long{
  val buffer=ByteArray(65536);var size=0L
  while(true){val n=input.read(buffer);if(n<0)break;if(n==0)continue;size+=n;require(size<=limit){"Pacote excede o limite"};digest?.update(buffer,0,n);out.write(buffer,0,n)}
  return size
 }
 /** Only two entries, exact SHA and length. No ZIP entry is used as a filesystem path. */
 fun extract(input:InputStream,original:File):Meta{
  try{ZipInputStream(BufferedInputStream(input)).use{zip->
   val first=zip.nextEntry?:error("Pacote vazio");require(first.name=="manifest.json"&&!first.isDirectory)
   val buffer=ByteArrayOutputStream();copy(zip,buffer,MAX_MANIFEST);zip.closeEntry()
   val meta=parse(buffer.toString("UTF-8"))
   val next=zip.nextEntry?:error("Instrumental ausente");require(next.name==meta.beatPath&&!next.isDirectory)
   val digest=MessageDigest.getInstance("SHA-256")
   val size=original.outputStream().buffered().use{copy(zip,it,meta.bytes,digest)}
   val actual=digest.digest().joinToString(""){String.format(java.util.Locale.ROOT,"%02x",it.toInt() and 255)}
   require(size==meta.bytes&&actual==meta.sha256){"Instrumental não confere com SHA-256/tamanho"}
   zip.closeEntry();require(zip.nextEntry==null){"Entradas extras no pacote"}
   return meta
  }}catch(e:Exception){original.delete();throw e}
 }
}
