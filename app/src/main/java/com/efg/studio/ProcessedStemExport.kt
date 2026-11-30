package com.efg.studio

import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.nio.file.Files

/** One full graph pass. Taps actual, latency-aligned audio entering Master, not isolated solo renders.
 * Intermediate buses that feed other buses are included only in the final send to Master.
 * All outputs are Float32 to preserve headroom; summing contributions reconstructs pre-master, not nonlinear Master FX. */
object ProcessedStemExport {
 internal fun channels(tracks:List<Wav.Track>,rack:MixRack.State):List<Int>{
  rack.order()
  val reachable=BooleanArray(MixRack.COUNT)
  fun visit(i:Int){if(reachable[i])return;reachable[i]=true;if(i!=0)rack.channel(i).sends.forEach{(to,gain)->if(gain>0f)visit(to)}}
  // LiveDsp sums clips sharing trackId before routing, using the first clip's destination.
  val seen=HashSet<String>()
  tracks.forEachIndexed{i,t->val id=t.id.ifBlank{i.toString()};if(seen.add(t.trackId.ifBlank{id}))visit(rack.assigned(id))}
  return (0 until MixRack.COUNT).filter{i->if(i==0)tracks.withIndex().distinctBy{(j,t)->t.trackId.ifBlank{t.id.ifBlank{j.toString()}}}.any{(j,t)->rack.assigned(t.id.ifBlank{j.toString()})==0}else reachable[i]&&(rack.channel(i).sends[0]?:0f)>0f}
 }
 fun render(tracks:List<Wav.Track>,archive:File,cache:File,master:Wav.Master,rack:MixRack.State,masterAnalysis:File?=null){
  require(tracks.isNotEmpty()&&tracks.size<=32&&!archive.exists())
  require(tracks.none{it.file.canonicalFile==archive.canonicalFile})
  val selected=channels(tracks,rack)
  val work=Files.createTempDirectory(cache.toPath(),"efg-stems-").toFile()
  val encoder=RenderEncoder(RenderFormat.FLOAT32,false)
  val files=linkedMapOf<Int,RandomAccessFile>()
  val names=selected.associateWith{i->if(i==0)"00-direto-master.wav" else String.format(java.util.Locale.ROOT,"%02d-%s.wav",i,rack.channel(i).name.replace(Regex("[^a-zA-Z0-9_-]"),"_").take(40).ifBlank{"canal"})}
  val bytes=ByteArray(256*8)
  var total=0;var written=0
  try{
   val sink=object:Wav.StemSink{
    override fun begin(frames:Int){
     total=frames
     // Scratch WAVs and ZIP can coexist. Refuse before filling storage.
     val needed=(selected.size+1L)*(frames*8L+58)*2+16*1024*1024L
     require(work.usableSpace>=needed){"Espaço insuficiente para stems processados"}
     for(i in selected){val f=RandomAccessFile(File(work,names.getValue(i)),"rw");files[i]=f;encoder.floatHeader(f,frames)}
    }
    override fun block(position:Int,frames:Int,latency:Int,inputs:Array<FloatArray>){
     val from=(latency-position).coerceIn(0,frames)
     val to=(latency+total-position).coerceIn(from,frames)
     if(to<=from)return
     for((i,f) in files){for(j in from*2 until to*2)encoder.write(bytes,j*4,inputs[i][j]);f.write(bytes,from*8,(to-from)*8)}
     written+=to-from
    }
   }
   val mix=File(work,"master-final.wav")
   Wav.mix(tracks,mix,master,rack,RenderFormat.FLOAT32,false,sink)
   check(written==total){"Stems com duração divergente"}
   if(masterAnalysis!=null)masterAnalysis.writeText(AudioForensics.analyze(mix).toString(2))
   for(f in files.values){check(f.length()==58L+total*8L);f.close()};files.clear()
   ZipOutputStream(BufferedOutputStream(archive.outputStream())).use{zip->
    zip.setLevel(1)
    zip.putNextEntry(ZipEntry("LEIA-ME.txt"))
    zip.write(("EFG Studio: WAV IEEE Float32 estéreo 48 kHz, duração comum. Stems representam contribuições reais pós-FX, pós-fader e sends alinhados na entrada do Master; efeitos compartilhados e sidechain processados em conjunto. Pistas diretas ao Master formam um grupo. A soma reconstrói a entrada do Master, não o master-final.wav após efeitos/dinâmica. Pistas mute/solo seguem o estado atual. Caudas respeitam o limite da sessão. Reduza ganho antes de converter se houver picos acima de 0 dBFS.\n").toByteArray(Charsets.UTF_8));zip.closeEntry()
    for(name in names.values+mix.name){zip.putNextEntry(ZipEntry(name));File(work,name).inputStream().use{it.copyTo(zip)};zip.closeEntry()}
   }
  }catch(e:Exception){archive.delete();throw e}finally{files.values.forEach{runCatching{it.close()}};work.deleteRecursively()}
 }
}
