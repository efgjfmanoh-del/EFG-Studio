#include <jni.h>
#include <array>
#include "dsp_pitch.h"
#include "dsp_formant.h"
#include "dsp_live_shift.h"
#include <new>
extern "C" JNIEXPORT jdoubleArray JNICALL Java_com_efg_studio_NativeDsp_estimatePitch(JNIEnv* env,jclass,jdoubleArray samples){
 if(!samples||env->GetArrayLength(samples)!=efg::pitchWindow)return nullptr;
 std::array<double,efg::pitchWindow> source{};
 env->GetDoubleArrayRegion(samples,0,efg::pitchWindow,source.data());
 if(env->ExceptionCheck())return nullptr;
 std::array<float,efg::pitchWindow> input{};
 for(int i=0;i<efg::pitchWindow;++i)input[i]=static_cast<float>(source[i]);
 const auto result=efg::estimatePitch(input.data(),efg::pitchWindow);
 if(result.hz<=0)return nullptr;
 const jdouble values[]={result.hz,result.confidence};
 auto out=env->NewDoubleArray(2);if(out)env->SetDoubleArrayRegion(out,0,2,values);
 return out;
}

extern "C" JNIEXPORT jboolean JNICALL Java_com_efg_studio_NativeDsp_formantDelta(JNIEnv* env,jclass,jfloatArray dry,jfloatArray wet,jfloatArray delta){
 constexpr int n=efg::formantSize;
 if(!dry||!wet||!delta||env->GetArrayLength(dry)!=n||env->GetArrayLength(wet)!=n||env->GetArrayLength(delta)!=n)return JNI_FALSE;
 std::array<float,n> a{},b{},d{};
 env->GetFloatArrayRegion(dry,0,n,a.data());if(env->ExceptionCheck())return JNI_FALSE;
 env->GetFloatArrayRegion(wet,0,n,b.data());if(env->ExceptionCheck())return JNI_FALSE;
 const bool ok=efg::formantDelta(a.data(),b.data(),d.data());
 env->SetFloatArrayRegion(delta,0,n,d.data());
 return ok?JNI_TRUE:JNI_FALSE;
}

namespace {efg::LiveShift* liveShift(jlong handle){return reinterpret_cast<efg::LiveShift*>(handle);}}
extern "C" JNIEXPORT jlong JNICALL Java_com_efg_studio_NativeDsp_createLiveShift(JNIEnv*,jclass){
 return reinterpret_cast<jlong>(new(std::nothrow) efg::LiveShift());
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_NativeDsp_resetLiveShift(JNIEnv*,jclass,jlong handle){if(auto* p=liveShift(handle))p->reset();}
extern "C" JNIEXPORT jboolean JNICALL Java_com_efg_studio_NativeDsp_processLiveShift(JNIEnv* env,jclass,jlong handle,jfloatArray input,jfloatArray output,jint offset,jint count,jdouble hz,jdouble semitones,jfloat speed,jboolean preserve){
 auto* p=liveShift(handle);
 if(!p||!input||!output||env->IsSameObject(input,output)||offset<0||count<=0||count>256||offset>env->GetArrayLength(input)-count||offset>env->GetArrayLength(output)-count)return JNI_FALSE;
 std::array<float,256> a{},b{};
 env->GetFloatArrayRegion(input,offset,count,a.data());if(env->ExceptionCheck())return JNI_FALSE;
 p->process(a.data(),b.data(),count,hz,semitones,speed,preserve==JNI_TRUE);
 env->SetFloatArrayRegion(output,offset,count,b.data());
 return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
}
extern "C" JNIEXPORT void JNICALL Java_com_efg_studio_NativeDsp_destroyLiveShift(JNIEnv*,jclass,jlong handle){delete liveShift(handle);}
