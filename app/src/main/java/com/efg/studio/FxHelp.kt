package com.efg.studio
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
object FxHelp {
 fun text(label:String):String=when(label){
  "Threshold"->"Nível a partir do qual o efeito reage. No Gate, níveis abaixo dele são atenuados."
  "Ratio"->"Proporção de compressão acima do threshold; 4:1 reduz quatro dB de entrada a um dB na saída."
  "Attack"->"Tempo de reação do controle de dinâmica. Valores pequenos agem mais depressa."
  "Release"->"Tempo para o ganho retornar após o sinal diminuir."
  "Makeup"->"Ganho aplicado depois da compressão."
  "Mix"->"Proporção do sinal processado (wet) e original (dry)."
  "Freq","Frequência","Corte"->"Frequência central ou de corte em Hertz."
  "Gain","Ganho"->"Aumento ou redução do nível em decibéis."
  "Q"->"Largura da banda: Q maior atua em uma região mais estreita."
  "Range"->"Limite máximo de redução aplicado pelo processador."
  "Room"->"Escala dos intervalos das reflexões do reverb."
  "Decay"->"Controle de duração da reverberação; este algoritmo inicial não calibra RT60."
  "Damping"->"Amortecimento das altas frequências nas repetições."
  "Time"->"Intervalo entre repetições, em milissegundos."
  "Feedback"->"Quantidade de sinal realimentada; maior valor produz mais repetições."
  "Hysteresis"->"Diferença entre limiar de abertura e fechamento; evita abrir e fechar repetidamente perto do limite."
  "Hold"->"Tempo mínimo em que o gate permanece aberto."
  "Depth"->"Profundidade da modulação do atraso no chorus."
  "Rate"->"Velocidade da modulação em Hertz."
  "Drive"->"Intensidade da saturação e dos harmônicos."
  "Output"->"Ganho de saída aplicado após o processamento."
  "Ceiling"->"Teto de pico de amostra. Não mede picos entre amostras (True Peak)."
  "Input"->"Ganho antes do limitador."
  "Width"->"Largura estéreo: 0% mono, 100% original, acima de 100% aumenta o componente lateral."
  "Low X","High X"->"Frequência de separação das bandas do compressor multibanda."
  "Graves","Médios","Agudos"->"Ganho da região de frequência indicada."
  "Redução"->"Intensidade da atenuação por sidechain."
  else->"Ajuste o parâmetro e compare o som com o bypass do efeito."
 }
}
@Composable fun HelpDot(label:String,description:String=FxHelp.text(label)){
 var show by remember{mutableStateOf(false)}
 Box(Modifier.size(28.dp).semantics{contentDescription="Ajuda: $label"}.clickable{show=true},contentAlignment=Alignment.Center){
  Box(Modifier.size(17.dp).border(1.dp,MaterialTheme.colorScheme.outline,CircleShape),contentAlignment=Alignment.Center){Text("?",fontSize=11.sp,color=MaterialTheme.colorScheme.primary)}
 }
 if(show)AlertDialog(onDismissRequest={show=false},title={Text(label)},text={Text(description)},confirmButton={TextButton(onClick={show=false}){Text("Entendi")}})
}
