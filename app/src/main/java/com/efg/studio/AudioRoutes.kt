package com.efg.studio
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
object AudioRoutes {
 const val AUTO=""
 fun key(d:AudioDeviceInfo):String{
  val address=if(Build.VERSION.SDK_INT>=28)d.address else ""
  return "${d.type}|${address}|${d.productName}"
 }
 fun label(d:AudioDeviceInfo):String{
  val type=when(d.type){
   AudioDeviceInfo.TYPE_BUILTIN_MIC->"Microfone interno"
   AudioDeviceInfo.TYPE_BUILTIN_SPEAKER->"Alto-falante"
   AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_USB_ACCESSORY->"USB"
   AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLUETOOTH_SCO,AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_BLE_SPEAKER->"Bluetooth"
   AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES->"Fone com fio"
   else->"Áudio"
  }
  return "$type · ${d.productName}"
 }
 fun devices(manager:AudioManager,input:Boolean)=manager.getDevices(if(input)AudioManager.GET_DEVICES_INPUTS else AudioManager.GET_DEVICES_OUTPUTS).toList()
 fun resolve(manager:AudioManager,input:Boolean,key:String):AudioDeviceInfo?{
  if(key==AUTO)return null
  val matches=devices(manager,input).filter{key(it)==key}
  require(matches.size==1){if(input)"Entrada selecionada indisponível ou ambígua" else "Saída selecionada indisponível ou ambígua"}
  return matches.first()
 }
}
