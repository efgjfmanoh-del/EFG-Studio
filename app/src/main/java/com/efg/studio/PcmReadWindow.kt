package com.efg.studio

import java.io.RandomAccessFile
import kotlin.math.min

/** Bounded read-ahead for immutable PCM data. Absolute byte offsets; seeks are supported.
 * Owned by one audio worker; does not own or close the file. */
class PcmReadWindow(private val file:RandomAccessFile,private val start:Long,private val end:Long,capacity:Int=16384,private val executor:java.util.concurrent.ExecutorService?=null){
 private val bytes=ByteArray(capacity)
 private var base=-1L
 private var available=0
 private data class Ahead(val base:Long,val data:ByteArray,val ns:Long)
 private var pending:java.util.concurrent.Future<Ahead>?=null
 private var ready:Ahead?=null
 private fun poll(){val task=pending?:return;if(!task.isDone)return;pending=null;ready=runCatching{task.get()}.getOrNull()?.also{fills++;diskBytes+=it.data.size;readNs+=it.ns;maxReadNs=maxOf(maxReadNs,it.ns)}}
 private fun schedule(next:Long){val worker=executor?:return;if(next>=end||pending!=null||ready?.base==next)return;ready=null;pending=runCatching{worker.submit<Ahead>{val begin=System.nanoTime();val data=ByteArray(min(bytes.size.toLong(),end-next).toInt());val buffer=java.nio.ByteBuffer.wrap(data);var offset=next;while(buffer.hasRemaining()){val n=file.channel.read(buffer,offset);if(n<=0)throw java.io.EOFException();offset+=n};Ahead(next,data,System.nanoTime()-begin)}}.getOrNull()}
 var fills=0L;private set
 var prefetchHits=0L;private set
 var synchronousFills=0L;private set
 var diskBytes=0L;private set
 var requestedBytes=0L;private set
 var readNs=0L;private set
 var maxReadNs=0L;private set
 companion object {
  /** Keep aggregate windows bounded while allowing longer read-ahead for small sessions. */
  fun capacityFor(clips:Int):Int=(1048576/clips.coerceAtLeast(1)).coerceIn(16384,65536)
 }
 init{require(capacity>0&&start>=0&&end>=start&&end<=file.length())}
 fun read(offset:Long,destination:ByteArray,count:Int){
  require(count in 0..destination.size&&offset>=start&&offset<=end&&count.toLong()<=end-offset)
  requestedBytes+=count
  var at=offset;var written=0
  while(written<count){
   if(at<base||at-base>=available){
    poll();val next=ready
    if(next!=null&&at>=next.base&&at-next.base<next.data.size){base=next.base;available=next.data.size;next.data.copyInto(bytes);ready=null;prefetchHits++}
    else{base=at;available=min(bytes.size.toLong(),end-at).toInt();val started=System.nanoTime();file.seek(base);file.readFully(bytes,0,available);val ns=System.nanoTime()-started;fills++;synchronousFills++;diskBytes+=available;readNs+=ns;maxReadNs=maxOf(maxReadNs,ns)}
   }
   val index=(at-base).toInt();val n=min(count-written,available-index)
   bytes.copyInto(destination,written,index,index+n)
   at+=n;written+=n
  }
  poll();if(base>=0)schedule(base+available)
 }
}
