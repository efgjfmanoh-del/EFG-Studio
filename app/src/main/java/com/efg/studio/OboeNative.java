package com.efg.studio;
final class OboeNative {
 private static final boolean LOADED;
 static { boolean ok=false;try{System.loadLibrary("efgstudiooboe");ok=true;}catch(LinkageError e){/* Standard remains available. */}LOADED=ok; }
 static boolean available(){return LOADED;}
 static native long open(int input,int output,int buffer,int source,boolean highResolution);
 static native int read(long handle,short[] pcm,int frames);
 static native int readFloat(long handle,float[] pcm,int frames);
 static native int writeFloat(long handle,float[] pcm,int offset,int samples);
 static native boolean resetOutput(long handle);
 static native long head(long handle);
 static native int[] info(long handle);
 static native long[] timestamps(long handle);
 static native void beginDrain(long handle);
 static native void close(long handle);
}
