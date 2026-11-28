package com.efg.studio
object ProjectLibrary {
 val stages=listOf("Nova","Em gravação","Em edição","Em mixagem","Refinar","Finalizada")
 data class Entry(val id:String,val name:String,val stage:String="Nova",val album:String="",val playlists:List<String> = emptyList(),val updated:Long=0L,val durationMs:Int=0,val audioCount:Int=-1,val favorite:Boolean=false)
 fun stage(value:String)=value.takeIf{it in stages}?:"Nova"
 fun playlists(value:String)=value.split(',').map{it.trim().take(48)}.filter{it.isNotEmpty()}.distinctBy{it.lowercase(java.util.Locale.ROOT)}.take(20)
 fun filter(items:List<Entry>,query:String="",stage:String="",album:String="",playlist:String="",favorites:Boolean=false):List<Entry>{
  val q=query.trim()
  return items.filter{e->(q.isEmpty()||e.name.contains(q,true)||e.album.contains(q,true)||e.playlists.any{it.contains(q,true)})&&(stage.isEmpty()||e.stage==stage)&&(album.isEmpty()||e.album.equals(album,true))&&(playlist.isEmpty()||e.playlists.any{it.equals(playlist,true)})&&(!favorites||e.favorite)}.sortedWith(compareByDescending<Entry>{it.updated}.thenBy{it.name.lowercase(java.util.Locale.ROOT)})
 }
}
