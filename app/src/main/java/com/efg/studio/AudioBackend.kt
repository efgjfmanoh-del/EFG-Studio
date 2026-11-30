package com.efg.studio
import android.media.AudioDeviceInfo

enum class AudioBackend(val label:String){
 STANDARD("Android Standard"),OBOE("EFG Oboe / AAudio · duplex callback experimental");
 companion object{
  fun parse(s:String)=entries.firstOrNull{it.name==s}?:STANDARD
  fun routeAllowed(usb:Boolean,hasOutput:Boolean,recording:Boolean,hasInput:Boolean)=usb&&hasOutput&&(!recording||hasInput)
  fun automatic(usbInput:Boolean,usbOutput:Boolean,recording:Boolean,nativeAvailable:Boolean,blocked:Boolean=false)=if(nativeAvailable&&!blocked&&usbOutput&&(!recording||usbInput))OBOE else STANDARD
  fun effective(requested:AudioBackend,automatic:Boolean,usbInput:Boolean,usbOutput:Boolean,recording:Boolean,nativeAvailable:Boolean,blocked:Boolean)=if(automatic)AudioBackend.automatic(usbInput,usbOutput,recording,nativeAvailable,blocked)else if(requested==OBOE&&usbOutput&&(!recording||usbInput)&&nativeAvailable)OBOE else STANDARD
  fun unstable(xruns:Int,lost:Int)=xruns>=3||lost>0
 }
}
internal class OboeIo(input:AudioDeviceInfo?,output:AudioDeviceInfo?,capture:Boolean,buffer:Int,source:CaptureQuality.Mode,rawSupported:Boolean,highResolution:Boolean=false):AutoCloseable{
 private var handle=0L
 private val usb=setOf(AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_HEADSET)
 init{
  require(AudioBackend.routeAllowed(output?.type in usb&&(!capture||input?.type in usb),output!=null,capture,input!=null)){"Oboe: selecione saída USB e, para gravar, entrada USB explicitamente."}
  require(!capture||source!=CaptureQuality.Mode.RAW||rawSupported){"Oboe: RAW não anunciado pelo dispositivo; escolha MIC ou VOICE_RECOGNITION."}
  check(OboeNative.available()){"Oboe indisponível nesta arquitetura. Volte ao Android Standard."}
  handle=OboeNative.open(if(capture)input!!.id else 0,output!!.id,buffer,source.ordinal,highResolution)
  check(handle!=0L){"Oboe não abriu a rota. Volte ao Android Standard."}
 }
 fun read(target:ShortArray,n:Int)=OboeNative.read(handle,target,n)
 fun readFloat(target:FloatArray,n:Int)=OboeNative.readFloat(handle,target,n)
 fun writeFloat(source:FloatArray,offset:Int,n:Int)=OboeNative.writeFloat(handle,source,offset,n)
 fun seek(){check(OboeNative.resetOutput(handle)){"Oboe: não foi possível reposicionar."}}
 fun head()=OboeNative.head(handle).coerceAtLeast(0L)
 fun info()=OboeNative.info(handle)
 fun timestamps()=OboeNative.timestamps(handle)
 fun beginDrain()=OboeNative.beginDrain(handle)
 override fun close(){val h=handle;handle=0L;if(h!=0L)OboeNative.close(h)}
}
