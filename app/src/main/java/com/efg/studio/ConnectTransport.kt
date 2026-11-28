package com.efg.studio
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import java.io.*
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.*
import org.json.JSONObject

/** One-shot immutable receipt, delivered only after durable import. */
class ConnectReceiptReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  val id=intent.getStringExtra("transferId")?:return
  if(runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false))
   context.getSharedPreferences("connectReceipts",Context.MODE_PRIVATE).edit().putBoolean(id,true).commit()
 }
}
object ConnectTransport{
 const val ACK="efgConnectReceipt"
 private const val LL_CERT="41e11a5e0087719f7fdf3f6854a68759a13a057c6d29a6c2e22be45f7f49dcee"
 fun trusted(context:Context,pkg:String):Boolean=runCatching{
  if(pkg !in listOf("com.lyriclab.efg","com.lyriclab.efg.qa"))return false
  val info=context.packageManager.getPackageInfo(pkg,if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES)
  val signs=if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners else info.signatures
  signs?.size==1&&MessageDigest.getInstance("SHA-256").digest(signs[0].toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}==LL_CERT
 }.getOrDefault(false)
 fun receipt(context:Context,id:String):PendingIntent{
  val i=Intent(context,ConnectReceiptReceiver::class.java).setData(android.net.Uri.parse("efgreceipt://studio/"+id)).putExtra("transferId",id)
  return PendingIntent.getBroadcast(context,0,i,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
 }
 fun incomingReceipt(context:Context,i:Intent?):PendingIntent?{
  val p=if(Build.VERSION.SDK_INT>=33)i?.getParcelableExtra(ACK,PendingIntent::class.java)else @Suppress("DEPRECATION") i?.getParcelableExtra<PendingIntent>(ACK)
  return p?.takeIf{it.creatorPackage?.let{pkg->trusted(context,pkg)}==true}
 }
 fun createReturn(raw:String,title:String,original:File,dest:File,transfer:String,revision:String):String{
  val source=EfgConnect.parse(raw);require(original.isFile&&original.length()==source.bytes)
  val o=JSONObject(raw);o.put("direction","toLyricLab").put("sourceApp","com.efg.studio").put("parentRevisionId",source.revisionId).put("revisionId",revision).put("transferId",transfer).put("title",title)
  val payload=o.toString().toByteArray(Charsets.UTF_8);require(payload.size<=EfgConnect.MAX_MANIFEST)
  val digest=MessageDigest.getInstance("SHA-256")
  try{ZipOutputStream(dest.outputStream().buffered()).use{z->z.putNextEntry(ZipEntry("manifest.json"));z.write(payload);z.closeEntry();z.putNextEntry(ZipEntry(source.beatPath));original.inputStream().buffered().use{input->val b=ByteArray(65536);var total=0L;while(true){val n=input.read(b);if(n<0)break;total+=n;require(total<=source.bytes);digest.update(b,0,n);z.write(b,0,n)};require(total==source.bytes)};z.closeEntry()}
   require(digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==source.sha256){"Instrumental original não confere"}
   return source.sourceApp
  }catch(e:Exception){dest.delete();throw e}
 }
}
