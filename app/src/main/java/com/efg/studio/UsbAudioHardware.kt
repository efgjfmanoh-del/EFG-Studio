package com.efg.studio

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager

object UsbAudioHardware {
 fun inventory(manager:UsbManager?):List<UsbAudioProfile.Hardware> =
  manager?.deviceList?.values?.map{d->
   val audio=d.deviceClass==UsbConstants.USB_CLASS_AUDIO||(0 until d.interfaceCount).any{d.getInterface(it).interfaceClass==UsbConstants.USB_CLASS_AUDIO}
   UsbAudioProfile.Hardware(d.vendorId,d.productId,runCatching{d.productName.orEmpty()}.getOrDefault(""),audio)
  }?.sortedWith(compareBy({it.vendor},{it.product},{it.name})).orEmpty()
 fun usb(d:AudioDeviceInfo)=d.type==AudioDeviceInfo.TYPE_USB_DEVICE||d.type==AudioDeviceInfo.TYPE_USB_HEADSET
 fun routes(manager:AudioManager,input:Boolean)=AudioRoutes.devices(manager,input).filter(::usb)
 fun resolve(manager:AudioManager,input:Boolean,choice:String,hardware:List<UsbAudioProfile.Hardware>):AudioDeviceInfo?{
  if(choice!=AudioRoutes.AUTO)return AudioRoutes.resolve(manager,input,choice)
  val candidates=routes(manager,input)
  return when(UsbAudioProfile.automatic(hardware,candidates.size)){
   UsbAudioProfile.Match.ABSENT->null
   UsbAudioProfile.Match.UNIQUE->candidates.single()
   UsbAudioProfile.Match.WAITING->error("Interface USB conectada; Android ainda não disponibilizou "+if(input)"a entrada USB." else "a saída USB.")
   UsbAudioProfile.Match.AMBIGUOUS->error("Mais de uma interface/rota USB: selecione "+if(input)"a entrada explicitamente." else "a saída explicitamente.")
  }
 }
 fun capabilities(d:AudioDeviceInfo):String{
  val rates=d.sampleRates.joinToString{it.toString()}.ifEmpty{"não especificadas"}
  val counts=d.channelCounts.joinToString().ifEmpty{"não especificados"}
  val formats=d.encodings.joinToString{when(it){
   AudioFormat.ENCODING_PCM_16BIT->"PCM16"
   AudioFormat.ENCODING_PCM_24BIT_PACKED->"PCM24 packed"
   AudioFormat.ENCODING_PCM_32BIT->"PCM32"
   AudioFormat.ENCODING_PCM_FLOAT->"Float"
   AudioFormat.ENCODING_PCM_8BIT->"PCM8"
   else->"formato $it"
  }}.ifEmpty{"não especificados"}
  return "Taxas: $rates Hz · canais: $counts · formatos: $formats"
 }
}
