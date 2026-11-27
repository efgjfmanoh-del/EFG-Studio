package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class StudioRefinementTest {
 @Test fun continuousLogKnobAndDetents(){
  val f=AnalogKnobMath.fraction(1000f,20f,20000f,true)
  assertEquals(1000f,AnalogKnobMath.value(f,20f,20000f,true),.01f)
  assertEquals(20f,AnalogKnobMath.value(-1f,20f,20000f,true),.01f)
  assertEquals(20000f,AnalogKnobMath.value(2f,20f,20000f,true),.1f)
  assertEquals(15,AnalogKnobMath.detent(.5f))
  assertEquals(30,AnalogKnobMath.detent(1f))
  assertEquals(.25f,AnalogKnobMath.fraction(-.5f,-1f,1f),.001f)
 }
 @Test fun noticeSeverityPreservesErrors(){
  assertEquals("error",NoticeTone.classify("Erro: falha na importação"))
  assertEquals("error",NoticeTone.classify("Áudio: rota indisponível · take parcial salvo"))
  assertEquals("warning",NoticeTone.classify("Limite de 32 pistas."))
  assertEquals("success",NoticeTone.classify("Take salvo."))
  assertEquals("info",NoticeTone.classify("Reprodução em tempo real"))
 }
}
