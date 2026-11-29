#include <jni.h>
#include <array>
#include "dsp_pitch.h"
#include "dsp_formant.h"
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
