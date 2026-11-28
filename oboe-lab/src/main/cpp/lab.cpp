#include <jni.h>
#include <oboe/Oboe.h>
#include <atomic>
#include <chrono>
#include <thread>
#include <sstream>
#include <memory>
#include "counters.h"
using namespace oboe;
static std::atomic<bool> cancelled{false},running{false};
class Callback final:public AudioStreamDataCallback {
 bool input_;
public:
 Counters counts;
 explicit Callback(bool input):input_(input){}
 DataCallbackResult onAudioReady(AudioStream*,void* data,int32_t n) override {
  if(input_)counts.input(static_cast<int16_t*>(data),n);
  else counts.output(static_cast<int16_t*>(data),n);
  return DataCallbackResult::Continue;
 }
};
static std::string info(AudioStream& s,Callback& c,int expected){
 std::ostringstream o;auto xr=s.getXRunCount();
 o<<"API: "<<(s.getAudioApi()==AudioApi::AAudio?"AAudio":"OpenSL ES")
  <<" | rota "<<s.getDeviceId()<<" / solicitada "<<expected
  <<"\nTaxa: "<<s.getSampleRate()<<" Hz | canais: "<<s.getChannelCount()
  <<"\nBurst: "<<s.getFramesPerBurst()<<" | buffer: "<<s.getBufferSizeInFrames()<<" | capacidade: "<<s.getBufferCapacityInFrames()
  <<"\nLowLatency: "<<(s.getPerformanceMode()==PerformanceMode::LowLatency?"sim":"nao")
  <<" | XRuns: "<<(xr?std::to_string(xr.value()):"indisponivel")
  <<"\nFrames: "<<c.counts.frames.load()<<" | callbacks: "<<c.counts.calls.load()<<"\n";
 return o.str();
}
static Result open(bool input,int device,int frames,Callback& cb,std::shared_ptr<AudioStream>& s){
 AudioStreamBuilder b;
 b.setDirection(input?Direction::Input:Direction::Output);
 b.setAudioApi(AudioApi::AAudio);b.setDeviceId(device);
 b.setFormat(AudioFormat::I16);b.setChannelCount(input?1:2);b.setSampleRate(48000);
 b.setPerformanceMode(PerformanceMode::LowLatency);b.setSharingMode(SharingMode::Shared);
 b.setDataCallback(&cb);if(input)b.setInputPreset(InputPreset::Unprocessed);
 auto r=b.openStream(s);
 if(r==Result::OK&&!input&&frames>0)s->setBufferSizeInFrames(frames);
 return r;
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_oboelab_LabActivity_nativeReset(JNIEnv*,jclass){cancelled.store(false);}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_oboelab_LabActivity_nativeCancel(JNIEnv*,jclass){cancelled.store(true);}
extern "C" JNIEXPORT jstring JNICALL Java_com_efg_studio_oboelab_LabActivity_nativeProbe(JNIEnv* env,jclass,jint inId,jint outId,jint frames){
 if(running.exchange(true))return env->NewStringUTF("Teste ativo");
 struct Reset{~Reset(){running.store(false);}} reset;
 Callback ic(true),oc(false);std::shared_ptr<AudioStream> in,out;std::ostringstream report;
 do{
  if(cancelled.load()||inId<=0||outId<=0){report<<"Cancelado ou rota invalida";break;}
  auto r=open(true,inId,0,ic,in);if(r!=Result::OK){report<<"Entrada: "<<convertToText(r);break;}
  r=open(false,outId,frames,oc,out);if(r!=Result::OK){report<<"Saida: "<<convertToText(r);break;}
  if(in->getFormat()!=AudioFormat::I16||out->getFormat()!=AudioFormat::I16||in->getChannelCount()!=1||out->getChannelCount()!=2||in->getSampleRate()!=48000||out->getSampleRate()!=48000){report<<"Formato negociado diferente; teste recusado";break;}
  if(cancelled.load()){report<<"Cancelado";break;}
  r=in->requestStart();if(r!=Result::OK){report<<"Iniciar entrada: "<<convertToText(r);break;}
  r=out->requestStart();if(r!=Result::OK){report<<"Iniciar saida: "<<convertToText(r);break;}
  for(int i=0;i<50&&!cancelled.load();i++){
   std::this_thread::sleep_for(std::chrono::milliseconds(100));
   if(in->getState()==StreamState::Disconnected||out->getState()==StreamState::Disconnected){cancelled.store(true);break;}
  }
  bool valid=!cancelled.load()&&in->getDeviceId()==inId&&out->getDeviceId()==outId&&ic.counts.frames.load()>0&&oc.counts.frames.load()>0&&in->getState()==StreamState::Started&&out->getState()==StreamState::Started;
  report<<(valid?"Rotas e callbacks confirmados":"Incompleto: rota divergente, cancelamento ou falha")<<"\n\nEntrada\n"<<info(*in,ic,inId)<<"Pico PCM: "<<ic.counts.peak.load()<<"/32768\n\nSaida silenciosa\n"<<info(*out,oc,outId);
 }while(false);
 if(out){out->stop();out->close();out.reset();}if(in){in->stop();in->close();in.reset();}
 report<<"\nDiagnostico sem DSP, sem loopback, sem gravacao. Nao mede round-trip.";
 return env->NewStringUTF(report.str().c_str());
}
