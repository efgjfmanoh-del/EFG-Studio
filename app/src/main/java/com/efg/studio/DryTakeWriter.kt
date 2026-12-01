package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Bounded preallocated queue. Disk work runs outside the audio worker.
 * A full queue stops capture explicitly instead of dropping or inventing samples. */
internal class DryTakeWriter(private val target:File,private val bits:Int,private val blockFrames:Int,capacity:Int=128){
 data class Result(val frames:Int,val error:String?,val payloadVerified:Boolean?=null,val payloadSha256:String?=null)
 private class Block(size:Int){val bytes=ByteArray(size);var frames=0}
 private val partial=File(target.parentFile,target.name+".part")
 private val free=ArrayBlockingQueue<Block>(capacity)
 private val ready=ArrayBlockingQueue<Block>(capacity)
 @Volatile private var accepting=true
 @Volatile private var failure:String?=null
 private val worker:Thread
 private val digest=java.security.MessageDigest.getInstance("SHA-256")
 private var ended=false
 init{
  require(bits==16||bits==24);require(blockFrames>0&&capacity>0)
  require(target.parentFile!!.usableSpace>=Wav.STORAGE_RESERVE+blockFrames*(bits/8)){"Espaço insuficiente para gravar"}
  require(!target.exists()&&partial.createNewFile()){"Take já existe"}
  RandomAccessFile(partial,"rw").use{Wav.header(it,1,0,bits);it.fd.sync()}
  repeat(capacity){free.add(Block(blockFrames*(bits/8)))}
  worker=thread(name="EFG-take-disk"){
   try{
    RandomAccessFile(partial,"rw").use{file->
     file.seek(44)
     var written=0L;var nextCheck=0L
     while(accepting||ready.isNotEmpty()){
      val item=ready.poll(20,TimeUnit.MILLISECONDS)?:continue
      try{val size=item.frames*(bits/8);if(written>=nextCheck){require(target.parentFile!!.usableSpace>=Wav.STORAGE_RESERVE+1048576L){"Espaço insuficiente; take parcial preservado"};nextCheck=written+1048576L};file.write(item.bytes,0,size);digest.update(item.bytes,0,size);written+=size}finally{free.add(item)}
     }
     file.fd.sync()
    }
   }catch(e:Exception){failure="Falha de escrita do take: "+(e.message?:e.javaClass.simpleName)}
  }
 }
 fun offer(bytes:ByteArray,frames:Int){
  check(accepting&&failure==null){failure?:"Gravação encerrada"}
  require(frames in 1..blockFrames&&bytes.size>=frames*(bits/8))
  val item=free.poll()?:error("Fila de gravação cheia; take parcial preservado")
  item.frames=frames;bytes.copyInto(item.bytes,0,0,frames*(bits/8))
  if(!ready.offer(item)){free.add(item);error("Fila de gravação cheia; take parcial preservado")}
 }
 /** Call after capture stops. Keep complete persisted frames even if the disk worker failed. */
 fun finish():Result{
  check(!ended);ended=true;accepting=false;worker.join()
  val count=((partial.length()-44L).coerceAtLeast(0)/(bits/8)).coerceAtMost(Wav.MAX_FRAMES.toLong()).toInt()
  if(count==0){partial.delete();return Result(0,failure)}
  return try{
   RandomAccessFile(partial,"rw").use{f->Wav.header(f,1,count,bits);PcmSamples.pad(f,count,bits/8);f.fd.sync()}
   val expected=digest.digest()
   val actual=java.security.MessageDigest.getInstance("SHA-256")
   RandomAccessFile(partial,"r").use{f->f.seek(44);val buf=ByteArray(65536);var remaining=count.toLong()*(bits/8)
    while(remaining>0){val n=minOf(remaining,buf.size.toLong()).toInt();f.readFully(buf,0,n);actual.update(buf,0,n);remaining-=n}}
   val hash=actual.digest()
   val verified=expected.contentEquals(hash)&&failure==null
   check(expected.contentEquals(hash)){"Hash do PCM persistido diverge; arquivo parcial preservado"}
   check(!target.exists()&&partial.renameTo(target)){"Não foi possível concluir arquivo"}
   Result(count,failure,verified,hash.joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')})
  }catch(e:Exception){Result(0,"Falha ao finalizar take; parcial preservado: "+e.message)}
 }
}
