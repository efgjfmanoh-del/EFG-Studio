package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class MixPresetCategory(val title:String,val tint:Long){
 LEAD("Voz principal",0xFF38BDF8),BACK("Ad-libs e back vocal",0xFFA78BFA),MASTER("Master AGR",0xFFF5B942),BEAT("Beat · espaço vocal",0xFFFB923C),PERSONAL("Meus presets",0xFF34D399)
}
internal object MixPresetLibrary{
 fun category(p:MixChainPresets.Entry)=when(p.id){
  "reference-vocal-chien"->MixPresetCategory.LEAD
  "reference-ad-lib-1","reference-back-vocal"->MixPresetCategory.BACK
  MobileMixPresets.CLEAN,MobileMixPresets.LOUD->MixPresetCategory.MASTER
  MobileMixPresets.BEAT->MixPresetCategory.BEAT
  else->MixPresetCategory.PERSONAL
 }
 fun factory()=ReferenceMixPresets.entries()+MobileMixPresets.entries()
 fun initial(channel:Int)=if(channel==0)MixPresetCategory.MASTER else MixPresetCategory.LEAD
}
@Composable internal fun PresetCategoryHeader(category:MixPresetCategory,count:Int,expanded:Boolean,toggle:()->Unit){
 val accent=Color(category.tint)
 Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer,RoundedCornerShape(9.dp)).clickable(onClick=toggle).semantics{stateDescription=if(expanded)"Expandido" else "Recolhido"}.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
  Box(Modifier.size(34.dp).background(accent.copy(alpha=.15f),RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){
   Canvas(Modifier.size(23.dp)){
    val w=size.width;val h=size.height;val sw=2.dp.toPx()
    fun line(x:Float,y:Float,a:Float,b:Float){drawLine(accent,Offset(w*x,h*y),Offset(w*a,h*b),sw,StrokeCap.Round)}
    when(category){
     MixPresetCategory.LEAD->{drawRoundRect(accent,Offset(w*.35f,h*.08f),Size(w*.30f,h*.52f),CornerRadius(w*.15f));drawArc(accent,0f,180f,false,Offset(w*.2f,h*.22f),Size(w*.6f,h*.53f),style=Stroke(sw));line(.5f,.75f,.5f,.92f);line(.32f,.92f,.68f,.92f)}
     MixPresetCategory.BACK->{for(i in 0..4){val x=.1f+i*.2f;val y=if(i%2==0).28f else .1f;line(x,y,x,1-y)}}
     MixPresetCategory.MASTER->{drawCircle(accent,w*.34f,Offset(w*.5f,h*.52f),style=Stroke(sw));line(.5f,.52f,.69f,.31f);line(.5f,.02f,.5f,.1f);line(.03f,.52f,.12f,.52f);line(.88f,.52f,.97f,.52f)}
     MixPresetCategory.BEAT->{for(i in 0..1)for(j in 0..1)drawRoundRect(accent.copy(alpha=if(i==j)1f else .55f),Offset(w*(.08f+i*.48f),h*(.08f+j*.48f)),Size(w*.35f,h*.35f),CornerRadius(w*.07f))}
     MixPresetCategory.PERSONAL->{line(.25f,.15f,.75f,.15f);line(.25f,.15f,.25f,.85f);line(.75f,.15f,.75f,.85f);line(.25f,.85f,.5f,.63f);line(.5f,.63f,.75f,.85f)}
    }
   }
  }
  Spacer(Modifier.width(9.dp));Text(category.title,Modifier.weight(1f),fontWeight=FontWeight.SemiBold,fontSize=13.sp)
  Text(count.toString(),fontSize=11.sp,color=accent);Spacer(Modifier.width(12.dp));Canvas(Modifier.size(12.dp)){val y=if(expanded).3f else .7f;val mid=if(expanded).7f else .3f;drawLine(accent,Offset(0f,size.height*y),Offset(size.width*.5f,size.height*mid),2.dp.toPx(),StrokeCap.Round);drawLine(accent,Offset(size.width*.5f,size.height*mid),Offset(size.width,size.height*y),2.dp.toPx(),StrokeCap.Round)}
 }
}
