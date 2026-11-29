package com.efg.studio;
/** One production pitch detector; host regression uses the same C++ source. */
final class NativeDsp {
 static {System.loadLibrary("efgdsp");}
 private NativeDsp(){}
 static native double[] estimatePitch(double[] samples);
 static native boolean formantDelta(float[] dry,float[] wet,float[] delta);
}
