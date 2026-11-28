#include <jni.h>
#include <oboe/Oboe.h>
#include <array>
#include <memory>
#include <string>
#include <algorithm>
using namespace oboe;
namespace {
constexpr int64_t TIMEOUT_NS=100000000;
constexpr int MAX_FRAMES=256;
struct Session {
 std::shared_ptr<AudioStream> input,output;
 int inputId=0,outputId=0;
 std::array<int16_t,MAX_FRAMES*2> pcm{};
 ~Session(){if(output){output->stop();output->close();}if(input){input->stop();input->close();}}
};
Session* ptr(jlong h){return reinterpret_cast<Session*>(h);}
void error(JNIEnv* env,const std::string& msg){auto cls=env->FindClass("java/lang/IllegalStateException");if(cls)env->ThrowNew(cls,msg.c_str());}
bool route(const std::shared_ptr<AudioStream>& s,int id){return s&&s->getDeviceId()==id&&s->getState()==StreamState::Started;}
Result openStream(bool input,int device,int buffer,int source,std::shared_ptr<AudioStream>& stream){
 AudioStreamBuilder b;
 b.setDirection(input?Direction::Input:Direction::Output);
 b.setAudioApi(AudioApi::AAudio);b.setDeviceId(device);
 b.setFormat(AudioFormat::I16);b.setChannelCount(input?1:2);b.setSampleRate(48000);
 b.setPerformanceMode(PerformanceMode::LowLatency);b.setSharingMode(SharingMode::Shared);
 if(input)b.setInputPreset(source==1?InputPreset::Unprocessed:source==2?InputPreset::VoiceRecognition:InputPreset::Generic);
 auto r=b.openStream(stream);if(r!=Result::OK)return r;
 if(stream->getAudioApi()!=AudioApi::AAudio||stream->getFormat()!=AudioFormat::I16||stream->getChannelCount()!=(input?1:2)||stream->getSampleRate()!=48000)return Result::ErrorInvalidFormat;
 if(!input&&buffer>0){auto actual=stream->setBufferSizeInFrames(buffer);if(!actual)return actual.error();}
 return Result::OK;
}
}
extern "C" JNIEXPORT jlong JNICALL Java_com_efg_studio_OboeNative_open(JNIEnv* env,jclass,jint input,jint output,jint buffer,jint source){
 if(output<=0||input<0||source<0||source>2){error(env,"Oboe: invalid route");return 0;}
 auto s=std::make_unique<Session>();s->inputId=input;s->outputId=output;
 auto r=openStream(false,output,buffer,source,s->output);
 if(r!=Result::OK){error(env,std::string("Oboe output: ")+convertToText(r));return 0;}
 if(input>0){
  r=openStream(true,input,buffer,source,s->input);
  if(r!=Result::OK){error(env,std::string("Oboe input: ")+convertToText(r));return 0;}
  r=s->input->start();if(r!=Result::OK){error(env,std::string("Oboe input start: ")+convertToText(r));return 0;}
 }
 r=s->output->start();if(r!=Result::OK){error(env,std::string("Oboe output start: ")+convertToText(r));return 0;}
 if(!route(s->output,output)||(input>0&&!route(s->input,input))){error(env,"Oboe: USB route not confirmed");return 0;}
 return reinterpret_cast<jlong>(s.release());
}
extern "C" JNIEXPORT jint JNICALL Java_com_efg_studio_OboeNative_read(JNIEnv* env,jclass,jlong h,jshortArray pcm,jint n){
 auto* s=ptr(h);
 if(!s||!route(s->input,s->inputId)||!route(s->output,s->outputId)||n<=0||n>MAX_FRAMES||env->GetArrayLength(pcm)<n){error(env,"Oboe: input or output disconnected");return -1;}
 auto r=s->input->read(s->pcm.data(),n,TIMEOUT_NS);
 if(!r){if(r.error()==Result::ErrorTimeout)return 0;error(env,std::string("Oboe read: ")+convertToText(r.error()));return -1;}
 if(!route(s->input,s->inputId)||!route(s->output,s->outputId)){error(env,"Oboe: USB route changed");return -1;}
 int got=r.value();if(got<0||got>n){error(env,"Oboe: invalid read size");return -1;}
 env->SetShortArrayRegion(pcm,0,got,s->pcm.data());return got;
}
extern "C" JNIEXPORT jint JNICALL Java_com_efg_studio_OboeNative_write(JNIEnv* env,jclass,jlong h,jshortArray pcm,jint offset,jint samples){
 auto* s=ptr(h);
 if(!s||!route(s->output,s->outputId)||(s->input&&!route(s->input,s->inputId))||samples<=0||samples>MAX_FRAMES*2||samples%2||offset<0||offset>env->GetArrayLength(pcm)-samples){error(env,"Oboe: output disconnected or invalid block");return -1;}
 env->GetShortArrayRegion(pcm,offset,samples,s->pcm.data());if(env->ExceptionCheck())return -1;
 auto r=s->output->write(s->pcm.data(),samples/2,TIMEOUT_NS);
 if(!r){if(r.error()==Result::ErrorTimeout)return 0;error(env,std::string("Oboe write: ")+convertToText(r.error()));return -1;}
 if(!route(s->output,s->outputId)){error(env,"Oboe: USB output changed");return -1;}
 int n=r.value();if(n<0||n>samples/2){error(env,"Oboe: invalid write size");return -1;}return n*2;
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_efg_studio_OboeNative_resetOutput(JNIEnv*,jclass,jlong h){
 auto* s=ptr(h);if(!s||!route(s->output,s->outputId)||(s->input&&!route(s->input,s->inputId)))return false;
 return s->output->pause()==Result::OK&&s->output->flush()==Result::OK&&s->output->start()==Result::OK&&route(s->output,s->outputId)&&(!s->input||route(s->input,s->inputId));
}
extern "C" JNIEXPORT jlong JNICALL Java_com_efg_studio_OboeNative_head(JNIEnv*,jclass,jlong h){
 auto* s=ptr(h);return s?s->output->getFramesRead():0;
}
extern "C" JNIEXPORT jintArray JNICALL Java_com_efg_studio_OboeNative_info(JNIEnv* env,jclass,jlong h){
 auto* s=ptr(h);if(!s){error(env,"Oboe closed");return nullptr;}
 auto xr=s->output->getXRunCount();auto& o=*s->output;
 jint v[]={s->input?s->input->getBufferSizeInFrames():-1,o.getBufferSizeInFrames(),o.getBufferCapacityInFrames(),o.getSampleRate(),o.getPerformanceMode()==PerformanceMode::LowLatency?1:0,xr?xr.value():-1};
 auto a=env->NewIntArray(6);if(a)env->SetIntArrayRegion(a,0,6,v);return a;
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_OboeNative_close(JNIEnv*,jclass,jlong h){delete ptr(h);}
