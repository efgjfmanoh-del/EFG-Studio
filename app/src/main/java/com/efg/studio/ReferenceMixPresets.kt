package com.efg.studio
/** User-provided screenshots. Original EFG DSP; non-equivalent control scales are approximations. */
object ReferenceMixPresets {
 const val FILTERED_DELAY="efg-filtered-stereo-delay"
 private fun slot(id:String,kind:Inserts.Kind)=Inserts.newSlot(id,kind)
 fun entries():List<MixChainPresets.Entry>{
  val vocal=listOf(
   slot("vc-eq",Inserts.Kind.MULTI_EQ).copy(bands=listOf(MultiEq.Band("low",MultiEq.Type.LOW_SHELF,250f,-12.5f),MultiEq.Band("mid",MultiEq.Type.BELL,2000f,.6f,1f),MultiEq.Band("high",MultiEq.Type.HIGH_SHELF,4000f,2.2f))),
   slot("vc-comp",Inserts.Kind.COMP).copy(a=-18.8f,b=4.1f,c=0f,attack=18f,release=222f,extra=6f),
   slot("vc-filter",Inserts.Kind.PARAMETRIC).copy(a=500f,b=-9.7f,c=3.4f),
   slot("vc-gate",Inserts.Kind.GATE).copy(a=-30f,b=80f,c=0f,extra=0f,attack=5f,release=200f),
   slot("vc-chorus",Inserts.Kind.CHORUS).copy(a=2.2f,b=6.1f,mix=.67f,model="bbd"),
   slot("vc-deesser",Inserts.Kind.DEESSER).copy(a=11425f,b=-26.6f),
   slot("vc-opto",Inserts.Kind.OPTO).copy(a=70f,b=9.12f,c=0f),
   slot("vc-reverb",Inserts.Kind.REVERB).copy(enabled=false,a=.45f,b=1.8f,c=.10f,mix=.16f),
   slot("vc-echo",Inserts.Kind.DELAY).copy(enabled=false,a=125f,b=.24f,c=0f,attack=20f,release=12000f,extra=0f,extra2=3f,mix=.14f,model=FILTERED_DELAY)
  )
  val adlib=listOf(
   slot("ad-gate",Inserts.Kind.GATE).copy(a=-25.9f,b=80f,c=0f,extra=0f,attack=15f,release=260f),
   slot("ad-eq",Inserts.Kind.MULTI_EQ).copy(bands=listOf(100f to -15f,200f to -15f,400f to -.1f,800f to 0f,1600f to 0f,3200f to .8f,6400f to 2f).mapIndexed{i,(hz,gain)->MultiEq.Band("g"+i,MultiEq.Type.BELL,hz,gain,1.4f)}),
   slot("ad-opto",Inserts.Kind.OPTO).copy(a=40f,b=3.36f,c=0f),
   slot("ad-chorus",Inserts.Kind.CHORUS).copy(a=.6f,b=3.5f,mix=.35f,model="bbd"),
   slot("ad-delay",Inserts.Kind.DELAY).copy(a=500f,b=.60f,c=-5f,attack=100f,release=16000f,extra=.704f,extra2=1f,mix=.28f,model=FILTERED_DELAY),
   slot("ad-reverb",Inserts.Kind.REVERB).copy(a=.9f,b=2.8f,c=.35f,mix=.60f)
  )
  return listOf(MixChainPresets.Entry("reference-vocal-chien","vocal chien",vocal),MixChainPresets.Entry("reference-ad-lib-1","ad lib 1",adlib))
 }
}
