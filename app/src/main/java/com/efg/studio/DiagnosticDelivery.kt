package com.efg.studio
import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.content.ClipData
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/** Only explicitly requested reports leave the app sandbox. No networking or storage permissions. */
internal object DiagnosticDelivery{
 fun newFile(context:Context):File {
  val dir=File(context.cacheDir,"efg-diagnostic-share")
  require(dir.isDirectory||dir.mkdirs())
  val cutoff=System.currentTimeMillis()-24*60*60*1000L
  dir.listFiles()?.filter{it.isFile&&(it.name.startsWith("EFG-audio-diagnostics-")||it.name.startsWith("EFG-audio-comparison-"))&&it.lastModified()<cutoff}?.forEach{it.delete()}
  return File(dir,"EFG-audio-diagnostics-"+System.currentTimeMillis()+"-"+UUID.randomUUID().toString().take(8)+".txt")
 }
 fun shareIntent(context:Context,file:File):Intent {
  require(file.isFile&&file.length()>0)
  val uri=FileProvider.getUriForFile(context,context.packageName+".diagnostics",file)
  return Intent.createChooser(Intent(Intent.ACTION_SEND).apply{
   type=if(file.extension=="zip")"application/zip" else "text/plain";putExtra(Intent.EXTRA_STREAM,uri);clipData=ClipData.newRawUri("EFG Studio · diagnóstico",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  },"Compartilhar diagnóstico EFG")
 }
 fun saveDownloads(context:Context,file:File,result:DiagnosticReport.Result):DiagnosticReport.Result{
  if(Build.VERSION.SDK_INT<29)return DiagnosticReport.Result(error="android_legacy")
  val snapshot=runCatching{DiagnosticReport.loadVerified(file,result)}.getOrElse{return DiagnosticReport.Result(error="private_read_failed")}
  val resolver=context.contentResolver
  val uri=runCatching{resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply{
   put(MediaStore.MediaColumns.DISPLAY_NAME,file.name)
   put(MediaStore.MediaColumns.MIME_TYPE,"text/plain")
   put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/EFG Studio")
   put(MediaStore.MediaColumns.IS_PENDING,1)
  })}.getOrNull()?:return DiagnosticReport.Result(error="downloads_create_failed")
  var published=false
  try{
   val check=DiagnosticReport.writeVerified(snapshot,{resolver.openOutputStream(uri,"wt")},{resolver.openInputStream(uri)})
   if(!check.ok)return check
   if(resolver.update(uri,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null)!=1)return DiagnosticReport.Result(error="downloads_publish_failed")
   // Verify again after publication, including visible size when reported by MediaStore.
   val size=resolver.query(uri,arrayOf(MediaStore.MediaColumns.SIZE),null,null,null)?.use{c->if(c.moveToFirst()&&!c.isNull(0))c.getLong(0)else null}
   if(size!=null&&size!=check.bytes.toLong())return DiagnosticReport.Result(error="downloads_size_mismatch")
   val actual=resolver.openInputStream(uri)?.use{it.readNBytesCompat(snapshot.data.size+1)}?:return DiagnosticReport.Result(error="downloads_read_failed")
   if(!actual.contentEquals(snapshot.data))return DiagnosticReport.Result(error="downloads_read_mismatch")
   published=true
   return check
  }catch(_:Exception){return DiagnosticReport.Result(error="downloads_failed")}
  finally{if(!published)runCatching{resolver.delete(uri,null,null)}}
 }
 private fun java.io.InputStream.readNBytesCompat(limit:Int):ByteArray{
  val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
  while(out.size()<limit){val n=read(buffer,0,minOf(buffer.size,limit-out.size()));if(n<=0)break;out.write(buffer,0,n)}
  return out.toByteArray()
 }
}
