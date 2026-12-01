#include <jni.h>
#include <oboe/Oboe.h>
#include <array>
#include <memory>
#include <string>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <thread>
#include <ctime>
#include "stereo_queue.h"
using namespace oboe;
namespace {
constexpr int MAX_FRAMES=256;
struct InputState : AudioStreamDataCallback {
 std::atomic<int> lost{0};
 std::atomic<bool> failed{false};
 virtual unsigned queued() const noexcept=0;
};
template<typename Sample> struct InputCallback final : InputState {
 efg::StereoQueue<4096,1,Sample> queue;
 unsigned queued() const noexcept override{return queue.queued();}
 DataCallbackResult onAudioReady(AudioStream*,void* data,int32_t frames) override {
  if(frames<=0)return DataCallbackResult::Continue;
  if(failed.load(std::memory_order_relaxed))return DataCallbackResult::Stop;
  const unsigned n=queue.push(static_cast<const Sample*>(data),static_cast<unsigned>(frames));
  if(n<static_cast<unsigned>(frames)){
   lost.store(frames-static_cast<int>(n),std::memory_order_relaxed);
   failed.store(true,std::memory_order_release);
   return DataCallbackResult::Stop;
  }
  return DataCallbackResult::Continue;
 }
};
struct OutputCallback final : AudioStreamDataCallback {
 efg::StereoQueue<4096,2,float> queue;
 std::atomic<int64_t> delivered{0},lastValidEnd{0},firstValid{-1};
 std::atomic<int> starved{0};
 std::atomic<bool> draining{false};
 int64_t total=0;
 bool started=false,primed=false;
 unsigned primeFrames=256;
 DataCallbackResult onAudioReady(AudioStream*,void* data,int32_t frames) override {
  if(frames<=0)return DataCallbackResult::Continue;
  const unsigned need=static_cast<unsigned>(frames);
  const bool drain=draining.load(std::memory_order_acquire);
  const unsigned queued=queue.queued();
  if(!drain&&((!primed&&queued<std::max(need,primeFrames))||queued<need)){
   if(primed&&started)starved.fetch_add(1,std::memory_order_relaxed);
   primed=false;std::fill_n(static_cast<float*>(data),need*2,0);total+=frames;return DataCallbackResult::Continue;
  }
  primed=true;
  const auto n=queue.pop(static_cast<float*>(data),need);
  if(n>0){if(!started)firstValid.store(total,std::memory_order_release);started=true;lastValidEnd.store(total+n,std::memory_order_relaxed);delivered.fetch_add(n,std::memory_order_release);}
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
 std::shared_ptr<InputState> capture;
 bool highResolution=false;
 std::array<float,MAX_FRAMES> floatPcm{};
 std::array<float,MAX_FRAMES*2> outputPcm{};
 std::array<int16_t,MAX_FRAMES*2> pcm{};
 ~Session(){if(output){output->stop();output->close();}if(input){input->stop();input->close();}}
};
Session* ptr(jlong h){return reinterpret_cast<Session*>(h);}
void error(JNIEnv* env,const std::string& msg){auto cls=env->FindClass("java/lang/IllegalStateException");if(cls)env->ThrowNew(cls,msg.c_str());}
bool route(const std::shared_ptr<AudioStream>& s,int id){return s&&s->getDeviceId()==id&&s->getState()==StreamState::Started;}
Result openStream(bool input,int device,int buffer,int source,std::shared_ptr<AudioStream>& stream,const std::shared_ptr<AudioStreamDataCallback>& callback={},AudioFormat format=AudioFormat::I16){
 AudioStreamBuilder b;
 b.setDirection(input?Direction::Input:Direction::Output);
 b.setAudioApi(AudioApi::AAudio);b.setDeviceId(device);
 b.setFormat(format);b.setChannelCount(input?1:2);b.setSampleRate(48000);
 b.setPerformanceMode(PerformanceMode::LowLatency);b.setSharingMode(SharingMode::Shared);
 b.setDataCallback(callback);
 if(input)b.setInputPreset(source==1?InputPreset::Unprocessed:source==2?InputPreset::VoiceRecognition:InputPreset::Generic);
 auto r=b.openStream(stream);if(r!=Result::OK)return r;
 if(stream->getAudioApi()!=AudioApi::AAudio||stream->getFormat()!=format||stream->getChannelCount()!=(input?1:2)||stream->getSampleRate()!=48000)return Result::ErrorInvalidFormat;
 if(!input&&buffer>0){auto actual=stream->setBufferSizeInFrames(buffer);if(!actual)return actual.error();}
 return Result::OK;
}
Result openOutput(Session& s){
 s.callback=std::make_shared<OutputCallback>();s.lastHead=0;
 const auto result=openStream(false,s.outputId,s.buffer,s.source,s.output,s.callback,AudioFormat::Float);
 if(result!=Result::OK)return result;
 const int target=s.buffer>0?s.buffer:256;
 s.queueLimit=static_cast<unsigned>(std::clamp(std::max(target,s.output->getFramesPerBurst()*2),128,4096));
 s.callback->primeFrames=std::min(s.queueLimit,static_cast<unsigned>(std::max(128,s.output->getFramesPerBurst()*2)));
 return Result::OK;
}
}
extern "C" JNIEXPORT jlong JNICALL Java_com_efg_studio_OboeNative_open(JNIEnv* env,jclass,jint input,jint output,jint buffer,jint source,jboolean highResolution){
 if(output<=0||input<0||source<0||source>2){error(env,"Oboe: invalid route");return 0;}
 auto s=std::make_unique<Session>();s->inputId=input;s->outputId=output;s->buffer=buffer;s->source=source;s->highResolution=input>0&&highResolution;
 auto r=openOutput(*s);
 if(r!=Result::OK){error(env,std::string("Oboe output: ")+convertToText(r));return 0;}
 if(input>0){
  if(s->highResolution)s->capture=std::make_shared<InputCallback<float>>();
  else s->capture=std::make_shared<InputCallback<int16_t>>();
  r=openStream(true,input,buffer,source,s->input,s->capture,s->highResolution?AudioFormat::Float:AudioFormat::I16);
  if(r!=Result::OK){error(env,std::string("Oboe input: ")+convertToText(r));return 0;}
  r=s->input->start();if(r!=Result::OK){error(env,std::string("Oboe input start: ")+convertToText(r));return 0;}
 }
 r=s->output->start();if(r!=Result::OK){error(env,std::string("Oboe output start: ")+convertToText(r));return 0;}
 if(!route(s->output,output)||(input>0&&!route(s->input,input))){error(env,"Oboe: USB route not confirmed");return 0;}
 return reinterpret_cast<jlong>(s.release());
}
namespace {
template<typename Sample> int readCapture(JNIEnv* env,Session* s,Sample* dst,int n){
 if(s&&s->capture&&s->capture->failed.load(std::memory_order_acquire)){error(env,"Oboe: capture FIFO overflow; take interrupted to avoid gaps");return -1;}
 if(!s||!s->capture||!route(s->input,s->inputId)||!route(s->output,s->outputId)||n<=0||n>MAX_FRAMES){error(env,"Oboe: input or output disconnected");return -1;}
 const auto capture=static_cast<InputCallback<Sample>*>(s->capture.get());
 const auto deadline=std::chrono::steady_clock::now()+std::chrono::milliseconds(100);
 do{
  if(capture->failed.load(std::memory_order_acquire)){error(env,"Oboe: capture FIFO overflow; take interrupted to avoid gaps");return -1;}
  if(!route(s->input,s->inputId)||!route(s->output,s->outputId)){error(env,"Oboe: USB route changed");return -1;}
  if(capture->queue.queued()>=static_cast<unsigned>(n)){
   const auto got=capture->queue.pop(dst,n);
   if(capture->failed.load(std::memory_order_acquire)){error(env,"Oboe: capture FIFO overflow; take interrupted to avoid gaps");return -1;}
   return static_cast<int>(got);
  }
  std::this_thread::sleep_for(std::chrono::microseconds(500));
 }while(std::chrono::steady_clock::now()<deadline);
 return 0;
}
}
extern "C" JNIEXPORT jint JNICALL Java_com_efg_studio_OboeNative_read(JNIEnv* env,jclass,jlong h,jshortArray pcm,jint n){
 auto* s=ptr(h);
 if(!s||s->highResolution||!pcm||n<=0||n>MAX_FRAMES||env->GetArrayLength(pcm)<n){error(env,"Oboe: invalid PCM16 capture block");return -1;}
 const int got=readCapture(env,s,s->pcm.data(),n);
 if(got>0)env->SetShortArrayRegion(pcm,0,got,s->pcm.data());
 return got;
}
extern "C" JNIEXPORT jint JNICALL Java_com_efg_studio_OboeNative_readFloat(JNIEnv* env,jclass,jlong h,jfloatArray pcm,jint n){
 auto* s=ptr(h);
 if(!s||!s->highResolution||!pcm||n<=0||n>MAX_FRAMES||env->GetArrayLength(pcm)<n){error(env,"Oboe: invalid Float32 capture block");return -1;}
 const int got=readCapture(env,s,s->floatPcm.data(),n);
 if(got>0)env->SetFloatArrayRegion(pcm,0,got,s->floatPcm.data());
 return got;
}
extern "C" JNIEXPORT jint JNICALL Java_com_efg_studio_OboeNative_writeFloat(JNIEnv* env,jclass,jlong h,jfloatArray pcm,jint offset,jint samples){
 auto* s=ptr(h);
 if(!s||!route(s->output,s->outputId)||(s->input&&!route(s->input,s->inputId))||samples<=0||samples>MAX_FRAMES*2||samples%2||offset<0||offset>env->GetArrayLength(pcm)-samples){error(env,"Oboe: output disconnected or invalid block");return -1;}
 env->GetFloatArrayRegion(pcm,offset,samples,s->outputPcm.data());if(env->ExceptionCheck())return -1;
 // Bounded wait on worker only.
 const auto deadline=std::chrono::steady_clock::now()+std::chrono::milliseconds(100);
 do{
  if(!route(s->output,s->outputId)||(s->input&&!route(s->input,s->inputId))){error(env,"Oboe: USB route changed");return -1;}
  const unsigned n=s->callback->queue.push(s->outputPcm.data(),samples/2,s->queueLimit);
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
 const auto ix=s->input?s->input->getXRunCount():ResultWithValue<int32_t>(Result::ErrorUnavailable);
 const int lost=s->capture?s->capture->lost.load(std::memory_order_relaxed):0;
 const int inX=ix?std::max(0,ix.value()):-1;
 const int known=(xr?std::max(0,xr.value()):0)+starvation+std::max(0,inX)+(lost>0?1:0);
 const int combined=known>0?known:((!xr||(s->input&&!ix))?-1:0);
 jint v[]={s->input?s->input->getBufferSizeInFrames():-1,o.getBufferSizeInFrames(),o.getBufferCapacityInFrames(),o.getSampleRate(),o.getPerformanceMode()==PerformanceMode::LowLatency?1:0,combined,static_cast<jint>(s->callback->queue.queued()),static_cast<jint>(s->queueLimit),inX,lost,s->capture?static_cast<jint>(s->capture->queued()):-1,xr?std::max(0,xr.value()):-1,starvation};
 auto a=env->NewIntArray(13);if(a)env->SetIntArrayRegion(a,0,13,v);return a;
}
extern "C" JNIEXPORT jlongArray JNICALL Java_com_efg_studio_OboeNative_timestamps(JNIEnv* env,jclass,jlong h){
 auto* s=ptr(h);
 if(!s||!s->input||!s->output||!s->capture||!s->callback||!route(s->input,s->inputId)||!route(s->output,s->outputId))return nullptr;
 const auto ix=s->input->getXRunCount(),ox=s->output->getXRunCount();
 if(!ix||!ox||ix.value()!=0||ox.value()!=0||s->capture->failed.load(std::memory_order_acquire)||s->callback->starved.load(std::memory_order_relaxed)!=0)return nullptr;
 const int64_t origin=s->callback->firstValid.load(std::memory_order_acquire);
 if(origin<0)return nullptr;
 int64_t ip=0,it=0,op=0,ot=0;
 if(s->input->getTimestamp(CLOCK_MONOTONIC,&ip,&it)!=Result::OK||s->output->getTimestamp(CLOCK_MONOTONIC,&op,&ot)!=Result::OK)return nullptr;
 if(ip<0||op<origin||it<=0||ot<=0)return nullptr;
 jlong values[]={ip,it,op-origin,ot};
 auto a=env->NewLongArray(4);if(a)env->SetLongArrayRegion(a,0,4,values);return a;
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_OboeNative_beginDrain(JNIEnv*,jclass,jlong h){
 auto* s=ptr(h);if(s&&s->callback)s->callback->draining.store(true,std::memory_order_release);
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_OboeNative_close(JNIEnv*,jclass,jlong h){delete ptr(h);}
