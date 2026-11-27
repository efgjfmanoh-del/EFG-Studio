package com.efg.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Isolated from ColumnScope/BoxScope overload resolution. */
@Composable
fun SlidingMixPanel(visible:Boolean,modifier:Modifier=Modifier,animated:Boolean=true,content:@Composable ()->Unit){
 AnimatedVisibility(
  visible=visible,
  modifier=modifier,
  enter=slideInHorizontally(tween(if(animated)220 else 0)){ -it },
  exit=slideOutHorizontally(tween(if(animated)180 else 0)){ -it }
 ){content()}
}
