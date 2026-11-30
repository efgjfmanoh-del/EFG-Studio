package com.efg.studio
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

val LocalCompactPlugin = compositionLocalOf { false }

/** Fits native interactive controls to the available area, without vertical scrolling. */
@Composable fun PluginViewport(modifier:Modifier=Modifier,content:@Composable ()->Unit){
 Layout(content={CompositionLocalProvider(LocalCompactPlugin provides true){
  Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(2.dp)){content()}
 }},modifier=modifier){measurables,constraints->
  val w=constraints.maxWidth;val h=constraints.maxHeight
  val child=measurables.single().measure(Constraints(minWidth=w,maxWidth=w,minHeight=0,maxHeight=Constraints.Infinity))
  val scale=if(child.height>h&&child.height>0)h.toFloat()/child.height else 1f
  layout(w,h){child.placeWithLayer(((w-child.width*scale)/2).roundToInt(),0){scaleX=scale;scaleY=scale;transformOrigin=TransformOrigin(0f,0f)}}
 }
}
@Composable fun PluginFaceTheme(s:Inserts.Slot,content:@Composable ()->Unit){
 val c=MaterialTheme.colorScheme
 val ink=when(s.model){
  PluginVariants.PASSIVE->Color(0xFFE8C58C)
  PluginVariants.GRAPHIC->Color(0xFF80BCF4)
  PluginVariants.MULTI->Color(0xFFF8A060)
  PluginVariants.AIR->Color(0xFF9EEBFF)
  "forge"->Color(0xFFFFAD57)
  "tube-stack"->Color(0xFFD7A5FF)
  "tape-color"->Color(0xFFD6B383)
  "flanger"->Color(0xFF7DD6ED)
  "phaser"->Color(0xFFC6A6FF)
  "tremolo"->Color(0xFFE6C36A)
  "auto-pan"->Color(0xFF77DDB0)
  "vibrato"->Color(0xFFFF94B1)
  else->when(s.kind){
   Inserts.Kind.FET->Color(0xFFFFA080)
   Inserts.Kind.OPTO,Inserts.Kind.VARIMU->Color(0xFFE8C58C)
   Inserts.Kind.VCA,Inserts.Kind.COMP->Color(0xFF65DCC0)
   Inserts.Kind.REVERB->Color(0xFFB6A0FF)
   Inserts.Kind.DELAY->Color(0xFFFFAD57)
   Inserts.Kind.CHORUS->Color(0xFF70DBD8)
   Inserts.Kind.SATURATOR,Inserts.Kind.DRIVE->Color(0xFFE8AE73)
   Inserts.Kind.MULTIBAND->Color(0xFFB3A4F4)
   else->c.primary
  }
 }
 MaterialTheme(colorScheme=c.copy(primary=ink),content=content)
}

/** Tune keeps native touch target sizes. Only content scrolls; transport stays fixed. */
@Composable fun TunePluginViewport(modifier:Modifier=Modifier,content:@Composable ()->Unit){
 CompositionLocalProvider(LocalCompactPlugin provides false){
  Column(modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(3.dp)){content()}
 }
}
