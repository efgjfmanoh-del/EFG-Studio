package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class InsertsTest {
 @Test fun individualChainAndGlobalMaster(){
  val n=256;val input=Array(2){FloatArray(n){10000f}};val out=ShortArray(n*2)
  val mixer=LiveDsp.Mixer(listOf("beat","vocal"),n)
  val flat=LiveDsp.Snapshot(mapOf("beat" to LiveDsp.Control(1f,-1f),"vocal" to LiveDsp.Control(1f,1f)))
  mixer.render(input,input,n,flat,-1,false,out)
  assertEquals(10000,out.last().toInt())
  val slot=Inserts.Slot("eq",Inserts.Kind.EQ,a=-12f,b=-12f,c=-12f)
  val changed=flat.copy(channels=flat.channels+("vocal" to LiveDsp.Control(1f,1f,inserts=listOf(slot))))
  mixer.render(input,input,n,changed,-1,false,out)
  assertEquals(10000,out[out.size-2].toInt())
  assertTrue(abs(out.last().toInt()-2512)<=2)
  val bypass=changed.copy(channels=flat.channels+("vocal" to LiveDsp.Control(1f,1f,inserts=listOf(slot.copy(enabled=false)))))
  mixer.render(input,input,n,bypass,-1,false,out)
  assertEquals(10000,out.last().toInt());assertTrue(input.all{row->row.all{it==10000f}})
  mixer.render(input,input,n,bypass.copy(master=Wav.Master(true,12f,-3f)),-1,false,out)
  assertTrue(abs(out.last().toInt())<=23200);assertEquals(out.last(),out[out.size-2])
 }
 @Test fun compressorAndOrder(){
  val eq=Inserts.Slot("eq",Inserts.Kind.EQ,a=8f,b=8f,c=8f)
  val comp=Inserts.Slot("comp",Inserts.Kind.COMP,a=-24f,b=6f)
  fun render(slots:List<Inserts.Slot>):Float{
   val chain=Inserts.Chain();var value=0f
   repeat(40){val l=FloatArray(256){10000f};val r=l.copyOf();chain.process(slots,l,r,256);value=l.last()}
   return value
  }
  assertTrue(render(listOf(comp))<5000)
  assertTrue(abs(render(listOf(eq,comp))-render(listOf(comp,eq)))>500)
 }
}
