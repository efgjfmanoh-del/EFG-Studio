package com.efg.studio
/** Conservative starting points using actual EFG DSP. No normalization, external routing or recording changes. */
object MobileMixPresets {
 const val CLEAN="efg-master-clean-mobile"
 const val LOUD="efg-master-loud-mobile"
 const val BEAT="efg-beat-vocal-pocket"
 private fun slot(id:String,kind:Inserts.Kind)=Inserts.newSlot(id,kind)
 private fun band(id:String,hz:Float,db:Float,q:Float=1f,type:MultiEq.Type=MultiEq.Type.BELL)=MultiEq.Band(id,type,hz,db,q)
 fun entries():List<MixChainPresets.Entry>{
  val clean=listOf(
   slot("mc-eq",Inserts.Kind.MULTI_EQ).copy(bands=listOf(band("low",120f,-1.5f,type=MultiEq.Type.LOW_SHELF),band("mud",280f,-1.8f,.85f),band("presence",3500f,1.2f,.9f),band("air",9500f,1.5f,type=MultiEq.Type.HIGH_SHELF))),
   slot("mc-glue",Inserts.Kind.COMP).copy(a=-12f,b=2f,c=1f,attack=28f,release=160f,extra=4f),
   slot("mc-warm",Inserts.Kind.SATURATOR).copy(a=2f,b=-2f,c=0f,mix=.18f),
   slot("mc-width",Inserts.Kind.WIDTH).copy(a=1.08f),
   slot("mc-limit",Inserts.Kind.LIMITER).copy(a=-1.2f,b=0f,release=120f)
  )
  val loud=listOf(
   slot("ml-eq",Inserts.Kind.MULTI_EQ).copy(bands=listOf(band("low",100f,-2f,type=MultiEq.Type.LOW_SHELF),band("mud",300f,-2.2f,.9f),band("presence",2800f,1.8f,.9f),band("air",10000f,2.5f,type=MultiEq.Type.HIGH_SHELF))),
   slot("ml-glue",Inserts.Kind.COMP).copy(a=-14f,b=2.5f,c=1.5f,attack=18f,release=140f,extra=5f),
   slot("ml-bands",Inserts.Kind.MULTIBAND).copy(extra=250f,extra2=3000f,compressionBands=listOf(Inserts.BandDynamics(-16f,2f,0f,25f,150f),Inserts.BandDynamics(-15f,2.2f,0f,18f,120f),Inserts.BandDynamics(-14f,1.8f,0f,8f,100f))),
   slot("ml-color",Inserts.Kind.SATURATOR).copy(a=3f,b=-3f,c=0f,mix=.22f),
   slot("ml-width",Inserts.Kind.WIDTH).copy(a=1.12f),
   slot("ml-limit",Inserts.Kind.LIMITER).copy(a=-1.2f,b=3f,release=100f)
  )
  val beat=listOf(
   slot("bp-eq",Inserts.Kind.MULTI_EQ).copy(bands=listOf(band("sub",30f,0f,.707f,MultiEq.Type.HIGH_PASS).copy(enabled=false),band("mud",250f,-1.5f,.9f),band("voice",2500f,-2f,.85f),band("edge",4200f,-1.2f,1.2f),band("air",10000f,.8f,type=MultiEq.Type.HIGH_SHELF).copy(enabled=false))),
   slot("bp-glue",Inserts.Kind.COMP).copy(a=-10f,b=1.8f,c=0f,attack=22f,release=120f,extra=4f),
   slot("bp-width",Inserts.Kind.WIDTH).copy(a=.98f)
  )
  return listOf(MixChainPresets.Entry(CLEAN,"AGR Master 01 — Clean Mobile",clean),MixChainPresets.Entry(LOUD,"AGR Master 02 — Loud Mobile",loud),MixChainPresets.Entry(BEAT,"Beat Fechado — Vocal Pocket",beat))
 }
 fun description(id:String)=when(id){
  CLEAN->"Master natural · dinâmica preservada · 5 efeitos"
  LOUD->"Master mais presente · controle multibanda · 6 efeitos"
  BEAT->"Instrumental estéreo pronto · espaço para a voz · 3 efeitos"
  else->"Referência vocal reconstruída"
 }
 fun advice(id:String)=when(id){
  CLEAN->"Comece com a mix sem clipar. Ajuste o input do limiter para redução leve (1–3 dB). Teto de amostra, não garantia de dBTP. Meça o render na página Master. Evite duplicar a dinâmica Master."
  LOUD->"Ajuste o input do limiter para redução moderada (2–4 dB), sem esmagar transientes. Compare em volume igual e meça LUFS/dBTP no render. Evite duplicar a dinâmica Master."
  BEAT->"Aplique ao canal do beat, não ao Master. O EQ já abre espaço sem sidechain. Opcional: no Mixer selecione a origem vocal, toque na seta do canal do beat e escolha Sidechain; o compressor passa a reagir ao detector vocal. Ajuste Threshold e nível de sidechain com a voz tocando. HP 30 Hz e brilho estão desligados, prontos para ativar se necessário."
  else->"Equivalências DSP EFG; confira a fidelidade com sua voz."
 }
}
