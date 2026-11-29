package com.efg.studio;
/** One production pitch detector; host regression uses the same C++ source. */
final class NativeDsp {
 static {System.loadLibrary("efgdsp");}
 private NativeDsp(){}
 static native double[] estimatePitch(double[] samples);
 static native boolean formantDelta(float[] dry,float[] wet,float[] delta);
 static native long createLiveShift();
 static native void resetLiveShift(long handle);
 static native boolean processLiveShift(long handle,float[] input,float[] output,int offset,int count,double hz,double semitones,float speedMs,boolean preserve);
 static native void destroyLiveShift(long handle);
}
