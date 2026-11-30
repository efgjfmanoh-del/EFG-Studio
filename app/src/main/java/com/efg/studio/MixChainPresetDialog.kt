package com.efg.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun MixChainPresetDialog(channel:Int,state:MixRack.Channel,canSave:Boolean,canApply:Boolean,read:()->String?,write:(String)->Boolean,apply:(MixChainPresets.Entry,Boolean)->Boolean,close:()->Unit){
 val c=MaterialTheme.colorScheme
 val initial=remember(channel){runCatching{MixChainPresets.decode(read())}}
 var entries by remember(channel){mutableStateOf(initial.getOrDefault(emptyList()))}
 var name by remember(channel){mutableStateOf("")}
 var selected by remember(channel){mutableStateOf<String?>(null)}
 var confirmReplace by remember{mutableStateOf<String?>(null)}
 var confirmDelete by remember{mutableStateOf<String?>(null)}
 var message by remember{mutableStateOf("")}
 val valid=initial.isSuccess
 val references=remember{MixPresetLibrary.factory()}
 var expanded by remember(channel){mutableStateOf(setOf(MixPresetLibrary.initial(channel)))}
 var showSave by remember(channel){mutableStateOf(false)}
 val available=references+entries
 val chosen=available.firstOrNull{it.id==selected}
 val duplicate=MixChainPresets.duplicate(entries,name)
 fun persist(next:List<MixChainPresets.Entry>):Boolean{
  val success=valid&&runCatching{write(MixChainPresets.encode(next))}.getOrDefault(false)
  if(success)entries=next else message="Não foi possível salvar. Biblioteca anterior preservada."
  return success
 }
 fun load(p:MixChainPresets.Entry,append:Boolean){
  val problem=MixChainPresets.problem(channel,state.inserts,p,append)
  if(!canApply||problem!=null){message=problem?:"Pare a reprodução/gravação antes de carregar.";return}
  if(apply(p,append))close()else message="Não foi possível carregar a cadeia."
 }
 AlertDialog(onDismissRequest=close,title={Column{Text("Presets da mix",fontWeight=FontWeight.Bold);Text((if(channel==0)"Master" else "Canal "+channel)+" · "+state.name+" · "+state.inserts.size+"/10",fontSize=12.sp,color=c.primary)}},text={
  Column(Modifier.fillMaxWidth().heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   if(!valid)Text("Biblioteca incompatível ou danificada. Nenhum dado será sobrescrito.",color=c.error)
   else{
    TextButton(onClick={showSave=!showSave},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(3.dp)){Text(if(showSave)"Salvar cadeia atual ▴" else "Salvar cadeia atual ▾",fontWeight=FontWeight.SemiBold)}
    if(showSave){
    if(state.inserts.isEmpty())Text("Adicione efeitos ao canal para salvar.",fontSize=11.sp,color=c.onSurfaceVariant)
    else Text(state.inserts.joinToString(" → "){FxPresets.label(it)},fontSize=11.sp,color=c.onSurfaceVariant)
    OutlinedTextField(name,{name=it.take(64);message=""},label={Text("Nome do preset")},placeholder={Text("Ex.: Vocal principal")},singleLine=true,modifier=Modifier.fillMaxWidth(),isError=duplicate)
    if(duplicate)Text("Já existe um preset com este nome.",fontSize=11.sp,color=c.error)
    Button(onClick={runCatching{MixChainPresets.capture(entries,name,state.inserts)}.onSuccess{p->if(persist(entries+p)){selected=p.id;expanded=expanded+MixPresetCategory.PERSONAL;name="";showSave=false;message="Preset salvo."}}.onFailure{message="Não foi possível salvar a cadeia."}},enabled=canSave&&state.inserts.isNotEmpty()&&name.isNotBlank()&&!duplicate&&entries.size<MixChainPresets.MAX_PRESETS,modifier=Modifier.fillMaxWidth()){Text("Salvar cadeia")}
    }
    HorizontalDivider()
    Text("Biblioteca EFG",fontWeight=FontWeight.SemiBold)
    for(category in MixPresetCategory.entries){
     val items=if(category==MixPresetCategory.PERSONAL)entries else references.filter{MixPresetLibrary.category(it)==category}
     PresetCategoryHeader(category,items.size,category in expanded){expanded=if(category in expanded)expanded-category else expanded+category}
     if(category in expanded){
      if(items.isEmpty())Text("Salve uma cadeia para reutilizá-la em outros projetos.",fontSize=11.sp,color=c.onSurfaceVariant)
      for(p in items){
       Row(Modifier.fillMaxWidth().background(if(p.id==selected)c.primaryContainer else c.surfaceContainerLow,RoundedCornerShape(7.dp)).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
        TextButton(onClick={selected=p.id;message=""},modifier=Modifier.weight(1f),contentPadding=PaddingValues(5.dp)){Column(Modifier.fillMaxWidth()){Text(p.name,maxLines=2,fontWeight=FontWeight.SemiBold,fontSize=13.sp);Text(if(category==MixPresetCategory.PERSONAL)p.slots.size.toString()+" plugins" else if(category==MixPresetCategory.MASTER||category==MixPresetCategory.BEAT)MobileMixPresets.description(p.id) else p.slots.size.toString()+" plugins · "+p.slots.count{it.enabled}+" ativos",fontSize=10.sp,color=c.onSurfaceVariant)}}
        if(category==MixPresetCategory.PERSONAL)TextButton(onClick={confirmDelete=p.id},enabled=canSave,contentPadding=PaddingValues(3.dp)){Text("Excluir",fontSize=10.sp,color=c.error)}
       }
      }
     }
    }
    chosen?.let{p->
     HorizontalDivider();Text(p.name+" · ordem dos efeitos",fontWeight=FontWeight.Bold)
     if(p in references)Text(MobileMixPresets.advice(p.id),fontSize=11.sp,color=c.onSurfaceVariant)
     p.slots.forEachIndexed{i,s->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text((i+1).toString().padStart(2,'0'),fontSize=11.sp,color=c.primary);Spacer(Modifier.width(7.dp));Text(FxPresets.label(s),Modifier.weight(1f),fontSize=12.sp);Text(if(s.enabled)"ON" else "OFF",fontSize=10.sp,color=if(s.enabled)c.primary else c.onSurfaceVariant)}}
     val replaceProblem=MixChainPresets.problem(channel,state.inserts,p,false)
     val appendProblem=MixChainPresets.problem(channel,state.inserts,p,true)
     if(!canApply)Text("Pare o áudio antes de carregar a cadeia.",fontSize=11.sp,color=c.onSurfaceVariant)
     if(replaceProblem!=null)Text(replaceProblem,fontSize=11.sp,color=c.error)
     if(state.fxBypass)Text("O canal está com FX em bypass. Ative FX para ouvir a cadeia.",fontSize=11.sp,color=c.error)
     Button(onClick={if(state.inserts.isEmpty())load(p,false)else confirmReplace=p.id},enabled=canApply&&replaceProblem==null,modifier=Modifier.fillMaxWidth()){Text(if(state.inserts.isEmpty())"Carregar neste canal" else "Substituir cadeia")}
     if(state.inserts.isNotEmpty())OutlinedButton(onClick={load(p,true)},enabled=canApply&&appendProblem==null,modifier=Modifier.fillMaxWidth()){Text("Acrescentar ao final")}
     if(appendProblem!=null&&replaceProblem==null)Text(appendProblem,fontSize=10.sp,color=c.onSurfaceVariant)
     Text("Volume, pan e roteamento do canal são preservados.",fontSize=11.sp,color=c.onSurfaceVariant)
    }
   }
   if(message.isNotEmpty())Text(message,fontSize=11.sp,color=c.primary)
  }
 },confirmButton={TextButton(onClick=close){Text("Fechar")}})
 confirmReplace?.let{id->available.firstOrNull{it.id==id}?.let{p->AlertDialog(onDismissRequest={confirmReplace=null},title={Text("Substituir a cadeia?")},text={Text("Os "+state.inserts.size+" efeitos atuais serão substituídos por “"+p.name+"”. Use Desfazer para recuperar a cadeia anterior.")},confirmButton={TextButton(onClick={confirmReplace=null;load(p,false)},enabled=canApply){Text("Substituir")}},dismissButton={TextButton(onClick={confirmReplace=null}){Text("Cancelar")}})}}
 confirmDelete?.let{id->entries.firstOrNull{it.id==id}?.let{p->AlertDialog(onDismissRequest={confirmDelete=null},title={Text("Excluir preset?")},text={Text("“"+p.name+"” será removido da biblioteca. Os canais que já usam essa cadeia não serão alterados.")},confirmButton={TextButton(onClick={if(persist(entries.filterNot{it.id==id})){if(selected==id)selected=null;message="Preset excluído."};confirmDelete=null},enabled=canSave){Text("Excluir",color=c.error)}},dismissButton={TextButton(onClick={confirmDelete=null}){Text("Cancelar")}})}}
}
