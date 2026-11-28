#include <jni.h>
#include <array>
#include "dsp_pitch.h"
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
