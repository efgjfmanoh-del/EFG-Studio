#include <jni.h>
#include <oboe/Oboe.h>
#include <array>
#include <memory>
#include <string>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <thread>
#include "stereo_queue.h"
using namespace oboe;
namespace {
constexpr int64_t TIMEOUT_NS=100000000;
constexpr int MAX_FRAMES=256;
struct OutputCallback final : AudioStreamDataCallback {
 efg::StereoQueue<4096> queue;
 std::atomic<int64_t> delivered{0},lastValidEnd{0};
 std::atomic<int> starved{0};
 std::atomic<bool> draining{false};
 int64_t total=0;
 bool started=false;
 DataCallbackResult onAudioReady(AudioStream*,void* data,int32_t frames) override {
  if(frames<=0)return DataCallbackResult::Continue;
  const auto n=queue.pop(static_cast<int16_t*>(data),static_cast<unsigned>(frames));
  if(n>0){started=true;lastValidEnd.store(total+n,std::memory_order_relaxed);delivered.fetch_add(n,std::memory_order_release);}
  total+=frames;
  if(started&&n<static_cast<unsigned>(frames)&&!draining.load(std::memory_order_acquire))starved.fetch_add(1,std::memory_order_relaxed);
  return DataCallbackResult::Continue;
 }
};
struct Session {
 std::shared_ptr<AudioStream> input,output;
 int inputId=0,outputId=0,buffer=0,source=0;
 unsigned queueLimit=256;
 int64_t lastHead=0;
 std::shared_ptr<OutputCallback> callback;
 std::array<int16_t,MAX_FRAMES*2> pcm{};
 ~Session(){if(output){output->stop();output->close();}if(input){input->stop();input->close();}}
};
Session* ptr(jlong h){return reinterpret_cast<Session*>(h);}
void error(JNIEnv* env,const std::string& msg){auto cls=env->FindClass("java/lang/IllegalStateException");if(cls)env->ThrowNew(cls,msg.c_str());}
bool route(const std::shared_ptr<AudioStream>& s,int id){return s&&s->getDeviceId()==id&&s->getState()==StreamState::Started;}
Result openStream(bool input,int device,int buffer,int source,std::shared_ptr<AudioStream>& stream,const std::shared_ptr<OutputCallback>& callback={}){
 AudioStreamBuilder b;
 b.setDirection(input?Direction::Input:Direction::Output);
 b.setAudioApi(AudioApi::AAudio);b.setDeviceId(device);
 b.setFormat(AudioFormat::I16);b.setChannelCount(input?1:2);b.setSampleRate(48000);
 b.setPerformanceMode(PerformanceMode::LowLatency);b.setSharingMode(SharingMode::Shared);
 if(!input)b.setDataCallback(callback);
 if(input)b.setInputPreset(source==1?InputPreset::Unprocessed:source==2?InputPreset::VoiceRecognition:InputPreset::Generic);
 auto r=b.openStream(stream);if(r!=Result::OK)return r;
 if(stream->getAudioApi()!=AudioApi::AAudio||stream->getFormat()!=AudioFormat::I16||stream->getChannelCount()!=(input?1:2)||stream->getSampleRate()!=48000)return Result::ErrorInvalidFormat;
 if(!input&&buffer>0){auto actual=stream->setBufferSizeInFrames(buffer);if(!actual)return actual.error();}
 return Result::OK;
}
Result openOutput(Session& s){
 s.callback=std::make_shared<OutputCallback>();s.lastHead=0;
 const auto result=openStream(false,s.outputId,s.buffer,s.source,s.output,s.callback);
 if(result!=Result::OK)return result;
 const int target=s.buffer>0?s.buffer:256;
 s.queueLimit=static_cast<unsigned>(std::clamp(std::max(target,s.output->getFramesPerBurst()*2),128,4096));
 return Result::OK;
}
}
extern "C" JNIEXPORT jlong JNICALL Java_com_efg_studio_OboeNative_open(JNIEnv* env,jclass,jint input,jint output,jint buffer,jint source){
 if(output<=0||input<0||source<0||source>2){error(env,"Oboe: invalid route");return 0;}
 auto s=std::make_unique<Session>();s->inputId=input;s->outputId=output;s->buffer=buffer;s->source=source;
 auto r=openOutput(*s);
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
 // Bounded wait on worker only.
 const auto deadline=std::chrono::steady_clock::now()+std::chrono::milliseconds(100);
 do{
  if(!route(s->output,s->outputId)||(s->input&&!route(s->input,s->inputId))){error(env,"Oboe: USB route changed");return -1;}
  const unsigned n=s->callback->queue.push(s->pcm.data(),samples/2,s->queueLimit);
  if(n)return static_cast<int>(n*2);
  std::this_thread::sleep_for(std::chrono::microseconds(500));
 }while(std::chrono::steady_clock::now()<deadline);
 return 0;
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_efg_studio_OboeNative_resetOutput(JNIEnv*,jclass,jlong h){
 auto* s=ptr(h);if(!s||!route(s->output,s->outputId)||(s->input&&!route(s->input,s->inputId)))return false;
 // Close old stream before replacing callback/queue; input stays open.
 s->output->stop();
 if(s->output->close()!=Result::OK)return false;
 s->output.reset();
 return openOutput(*s)==Result::OK&&s->output->start()==Result::OK&&route(s->output,s->outputId)&&(!s->input||route(s->input,s->inputId));
}
extern "C" JNIEXPORT jlong JNICALL Java_com_efg_studio_OboeNative_head(JNIEnv*,jclass,jlong h){
 auto* s=ptr(h);if(!s||!s->output||!s->callback)return 0;
 // Conservative estimate: hardware frame position minus silence/gaps.
 const auto delivered=s->callback->delivered.load(std::memory_order_acquire);
 const auto pending=std::max<int64_t>(0,s->callback->lastValidEnd.load(std::memory_order_acquire)-s->output->getFramesRead());
 s->lastHead=std::max(s->lastHead,std::max<int64_t>(0,delivered-pending));
 return s->lastHead;
}
extern "C" JNIEXPORT jintArray JNICALL Java_com_efg_studio_OboeNative_info(JNIEnv* env,jclass,jlong h){
 auto* s=ptr(h);if(!s||!s->output||!s->callback){error(env,"Oboe closed");return nullptr;}
 auto xr=s->output->getXRunCount();auto& o=*s->output;
 const int starvation=s->callback->starved.load(std::memory_order_relaxed);
 const int combined=xr?std::max(0,xr.value())+starvation:starvation>0?starvation:-1;
 jint v[]={s->input?s->input->getBufferSizeInFrames():-1,o.getBufferSizeInFrames(),o.getBufferCapacityInFrames(),o.getSampleRate(),o.getPerformanceMode()==PerformanceMode::LowLatency?1:0,combined,static_cast<jint>(s->callback->queue.queued()),static_cast<jint>(s->queueLimit)};
 auto a=env->NewIntArray(8);if(a)env->SetIntArrayRegion(a,0,8,v);return a;
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_OboeNative_beginDrain(JNIEnv*,jclass,jlong h){
 auto* s=ptr(h);if(s&&s->callback)s->callback->draining.store(true,std::memory_order_release);
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_OboeNative_close(JNIEnv*,jclass,jlong h){delete ptr(h);}
