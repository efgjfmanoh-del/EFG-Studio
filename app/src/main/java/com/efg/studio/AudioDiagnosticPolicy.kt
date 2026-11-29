package com.efg.studio
/** Evidence labels, not definitive diagnosis of audible artifacts. */
object AudioDiagnosticPolicy {
 fun signals(xruns:Int,lost:Int,over:Long,blocks:Long,clipped:Long):List<String>{
  val out=mutableListOf<String>()
  if(xruns>0)out.add("transport_xrun")
  if(lost>0)out.add("capture_fifo_loss")
  if(blocks>=20&&over>blocks/20)out.add("processing_over_budget")
  if(clipped>0)out.add("input_clipping")
  if(xruns<0)out.add("xrun_counter_unavailable")
  return out
 }
 fun errorKind(message:String?):String=when{
  message==null->"none"
  message.contains("FIFO",true)->"capture_fifo"
  message.contains("disconnect",true)||message.contains("desconect",true)||message.contains("rota",true)||message.contains("route",true)->"route"
  message.contains("Oboe",true)->"oboe"
  message.contains("captura",true)||message.contains("input",true)->"capture"
  message.contains("saída",true)||message.contains("output",true)->"output"
  message.startsWith("Falha ao finalizar take:",true)||message.startsWith("Falha ao gravar WAV",true)->"take_io"
  else->"other"
 }
}
