package com.efg.studio

/** Boundary conversion only. Mixer uses PCM16-scaled float; Android Float uses [-1,1].
 * Saturate at the physical output, not in the dry take or offline Float32 render. */
internal object LiveOutputPrecision {
 fun normalize(data:FloatArray,count:Int){
  require(count in 0..data.size)
  for(i in 0 until count){val v=data[i];check(v.isFinite()){"Amostra de saída inválida"};data[i]=(v/32768f).coerceIn(-1f,1f)}
 }
 fun diagnosticUnits(data:FloatArray,count:Int){require(count in 0..data.size);for(i in 0 until count)data[i]*=32768f}
}
