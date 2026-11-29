package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable fun OptoPanel(slot:Inserts.Slot,reduction:Float?,enabled:Boolean,edit:((Inserts.Slot)->Inserts.Slot)->Unit){
 val c=MaterialTheme.colorScheme
 val brass=Color(0xFFD7BF96);val dark=Color(0xFF292521);val amber=Color(0xFFFFC76D)
 Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFFBCA98D),Color(0xFF75634D),Color(0xFF302A24))),RoundedCornerShape(10.dp)).border(1.dp,brass,RoundedCornerShape(10.dp)).padding(9.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("OPTO",fontSize=28.sp,fontWeight=FontWeight.Black,color=dark);Text("Optical leveling amplifier",fontSize=11.sp,color=dark,fontWeight=FontWeight.Bold)};Text("EFG",fontSize=18.sp,fontWeight=FontWeight.Bold,color=dark)}
  Column(Modifier.fillMaxWidth().background(Color(0xFF211B16),RoundedCornerShape(8.dp)).border(2.dp,Color(0xFF504031),RoundedCornerShape(8.dp)).padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Box(Modifier.fillMaxWidth().height(146.dp).background(Brush.verticalGradient(listOf(Color(0xFF8B4B20),amber,Color(0xFFF4D69A))),RoundedCornerShape(5.dp))){
    Canvas(Modifier.fillMaxSize()){
     val cx=size.width*.5f;val cy=size.height*.90f;val radius=min(size.width*.46f,size.height*.76f)
     fun point(angle:Float,r:Float):Offset{val a=angle*PI.toFloat()/180;return Offset(cx+cos(a)*r,cy+sin(a)*r)}
     fun angle(db:Float)=-150f+(30f-db.coerceIn(0f,30f))/30f*120f
     drawArc(dark,210f,120f,false,topLeft=Offset(cx-radius,cy-radius),size=Size(radius*2,radius*2),style=Stroke(1.3.dp.toPx()))
     for(i in 0..30){val a=angle(i.toFloat());drawLine(if(i<3)Color(0xFFA6291B)else dark,point(a,radius),point(a,radius-if(i%5==0)13.dp.toPx()else 6.dp.toPx()),strokeWidth=if(i%5==0)1.5.dp.toPx()else .8.dp.toPx())}
     val needle=angle((reduction?:0f).coerceIn(0f,30f));drawLine(Color(0xFF321B15),Offset(cx,cy),point(needle,radius*.94f),2.dp.toPx(),StrokeCap.Round);drawCircle(dark,6.dp.toPx(),Offset(cx,cy))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=5.dp),horizontalArrangement=Arrangement.SpaceBetween){listOf("30","20","10","5","0").forEach{Text(it,color=dark,fontSize=11.sp,fontWeight=FontWeight.Bold)}}
    Text("GR",Modifier.align(Alignment.Center).padding(top=30.dp),fontSize=17.sp,fontWeight=FontWeight.Bold,color=dark)
   }
   Text(if(reduction==null)"GR — dB" else String.format(java.util.Locale.ROOT,"GR −%.1f dB",reduction),fontSize=15.sp,color=amber,fontWeight=FontWeight.Bold)
  }
  Surface(shape=RoundedCornerShape(6.dp),color=c.surfaceContainerLowest){
   Column(Modifier.fillMaxWidth().padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
     FxKnob("Peak Reduction",slot.a,0f..100f,"%",enabled){v->edit{it.copy(a=v)}}
     FxKnob("Gain",slot.b,-12f..24f,"dB",enabled){v->edit{it.copy(b=v)}}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
     FilterChip(selected=slot.c<.5f,onClick={edit{it.copy(c=0f)}},enabled=enabled,label={Text("Compress")})
     FilterChip(selected=slot.c>=.5f,onClick={edit{it.copy(c=1f)}},enabled=enabled,label={Text("Limit")})
    }
    FxKnob("Mix",slot.mix*100f,0f..100f,"%",enabled){v->edit{it.copy(mix=v/100f)}}
   }
  }
  Text("Resposta óptica · memória de programa",fontSize=10.sp,color=brass)
 }
}
