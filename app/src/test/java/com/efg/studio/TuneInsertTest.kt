package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class TuneInsertTest{
 @Test fun autoManual(){val s=Inserts.newSlot("v",Inserts.Kind.TUNE);val a=TuneInsert.resolve(s,"E♭ menor");assertEquals(3,TuneInsert.settings(a).root);assertEquals(TuneCorrection.Scale.MINOR,TuneInsert.settings(a).scale);assertEquals(7,TuneInsert.settings(TuneInsert.resolve(s,"G maior")).root);val m=a.copy(c=0f);assertEquals(m,TuneInsert.resolve(m,"G maior"))}
 @Test fun blendDry(){val s=Inserts.newSlot("eq",Inserts.Kind.EQ).copy(a=12f,blend=0f);val l=FloatArray(256){1000f};val r=l.copyOf();Inserts.Chain().use{it.process(listOf(s),l,r,256)};assertTrue(l.all{it==1000f});assertArrayEquals(l,r,0f)}
 @Test fun tuneProducesCorrectedSignal(){val s=Inserts.newSlot("v",Inserts.Kind.TUNE).copy(attack=5f,mix=1f);val hz=226.0;val n=48000;val y=FloatArray(n);Inserts.Chain().use{c->var at=0;while(at<n){val count=min(256,n-at);val l=FloatArray(count){(7000*sin(2*PI*hz*(at+it)/48000)).toFloat()};val r=l.copyOf();c.process(listOf(s),l,r,count);assertArrayEquals(l,r,0f);l.copyInto(y,at);at+=count}}
 fun power(f:Double):Double{var a=0.0;var b=0.0;for(i in 12000 until n){val p=2*PI*f*i/48000;a+=y[i]*cos(p);b+=y[i]*sin(p)};return a*a+b*b}
 assertTrue(power(220.0)>power(hz)*4)}
}
