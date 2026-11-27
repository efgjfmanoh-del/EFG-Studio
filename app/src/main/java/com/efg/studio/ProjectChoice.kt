package com.efg.studio
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable fun ProjectChoice(title:String,value:String,options:List<Pair<String,String>>,enabled:Boolean,onChange:(String)->Unit){
 var expanded by remember{mutableStateOf(false)}
 Column(Modifier.fillMaxWidth()){
  Text(title,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
  Box(Modifier.fillMaxWidth()){
   OutlinedButton(onClick={expanded=true},enabled=enabled,modifier=Modifier.fillMaxWidth()){Text((options.firstOrNull{it.first==value}?.second?:"Dispositivo indisponível")+"  ▾",maxLines=2)}
   DropdownMenu(expanded,{expanded=false}){options.forEach{(k,v)->DropdownMenuItem(text={Text(v)},onClick={onChange(k);expanded=false})}}
  }
 }
}
