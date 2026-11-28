package com.efg.studio.oboelab;
import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Bundle;
import android.widget.*;
import java.util.ArrayList;
public final class LabActivity extends Activity{
 static{System.loadLibrary("efgoboe");}
 private static native String nativeProbe(int input,int output,int frames);
 private static native void nativeReset();
 private static native void nativeCancel();
 private final ArrayList<AudioDeviceInfo> inputs=new ArrayList<>(),outputs=new ArrayList<>();
 private Spinner input,output,buffer;private TextView report;private Button start,stop,refresh;
 private boolean active=false,foreground=false;
 private int px(int dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
 private TextView label(LinearLayout root,String text){TextView t=new TextView(this);t.setText(text);t.setTextSize(15);t.setPadding(0,px(8),0,px(4));root.addView(t);return t;}
 private Spinner spinner(LinearLayout root){Spinner s=new Spinner(this);root.addView(s,new LinearLayout.LayoutParams(-1,px(52)));return s;}
 private Button button(LinearLayout root,String text){Button b=new Button(this);b.setText(text);root.addView(b);return b;}
 @Override public void onCreate(Bundle state){
  super.onCreate(state);ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(px(16),px(24),px(16),px(24));root.setBackgroundColor(0xff0b2530);scroll.addView(root);setContentView(scroll);
  TextView title=label(root,"EFG Audio Lab · 0.1");title.setTextSize(24);title.setTextColor(0xff4fb0d8);
  label(root,"Oboe / AAudio · teste USB de 5 segundos. PCM em memória; saída silenciosa. Sem gravação ou projetos.");
  label(root,"Entrada USB");input=spinner(root);label(root,"Saída USB");output=spinner(root);
  label(root,"Buffer de saída solicitado");buffer=spinner(root);buffer.setAdapter(adapter(new String[]{"Automático","128","256","512","1024","2048"}));buffer.setSelection(2);
  refresh=button(root,"Atualizar dispositivos");start=button(root,"Iniciar diagnóstico");stop=button(root,"Cancelar");stop.setEnabled(false);
  report=label(root,"Conecte e selecione as duas rotas USB.");report.setTextIsSelectable(true);
  refresh.setOnClickListener(v->loadDevices());start.setOnClickListener(v->request());stop.setOnClickListener(v->nativeCancel());loadDevices();
 }
 private ArrayAdapter<String> adapter(String[] names){ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return a;}
 private void fill(Spinner s,ArrayList<AudioDeviceInfo> list,int direction){
  list.clear();ArrayList<String> names=new ArrayList<>();names.add("Selecione uma rota");
  for(AudioDeviceInfo d:getSystemService(AudioManager.class).getDevices(direction)){
   if(d.getType()==AudioDeviceInfo.TYPE_USB_DEVICE||d.getType()==AudioDeviceInfo.TYPE_USB_HEADSET){list.add(d);names.add(d.getProductName()+" · ID "+d.getId());}
  }
  s.setAdapter(adapter(names.toArray(new String[0])));
 }
 private void loadDevices(){if(active)return;fill(input,inputs,AudioManager.GET_DEVICES_INPUTS);fill(output,outputs,AudioManager.GET_DEVICES_OUTPUTS);}
 private void request(){
  if(active||!foreground)return;
  if(input.getSelectedItemPosition()<1||output.getSelectedItemPosition()<1){report.setText("Selecione entrada e saída USB.");return;}
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7);return;}
  launch();
 }
 @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==7&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)request();else report.setText("Microfone não autorizado.");}
 private void launch(){
  if(active||!foreground)return;
  int i=inputs.get(input.getSelectedItemPosition()-1).getId(),o=outputs.get(output.getSelectedItemPosition()-1).getId();
  int b=new int[]{0,128,256,512,1024,2048}[buffer.getSelectedItemPosition()];
  active=true;nativeReset();setControls(false);report.setText("Diagnóstico em andamento…");
  new Thread(()->{String result=nativeProbe(i,o,b);runOnUiThread(()->{active=false;if(!isDestroyed()){report.setText(result);setControls(true);}});},"EFG-oboe-lab").start();
 }
 private void setControls(boolean enabled){start.setEnabled(enabled);refresh.setEnabled(enabled);input.setEnabled(enabled);output.setEnabled(enabled);buffer.setEnabled(enabled);stop.setEnabled(!enabled);}
 @Override public void onStart(){super.onStart();foreground=true;}
 @Override public void onStop(){foreground=false;nativeCancel();super.onStop();}
}
