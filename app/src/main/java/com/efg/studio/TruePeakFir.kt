package com.efg.studio
import kotlin.math.abs
/** ITU-R BS.1770-5 Annex 2 example 48-tap, 4-phase interpolation, 48 kHz input.
 * Floating point avoids the optional integer attenuation. Zero-pad the tail at EOF. */
internal class TruePeakFir {
 private val ring=DoubleArray(12);private var pos=0
 var peak=0.0;private set
 fun push(x:Double){
  require(x.isFinite());ring[pos]=x;pos=(pos+1)%12
  peak=maxOf(peak,abs(x))
  for(p in coefficients){var y=0.0;var k=pos
   for(c in p){k=if(k==0)11 else k-1;y+=c*ring[k]}
   peak=maxOf(peak,abs(y))
  }
 }
 fun finish():Double{repeat(11){push(0.0)};return peak}
 companion object{
  private val a=doubleArrayOf(.001708984375,.010986328125,-.0196533203125,.033203125,-.0594482421875,.1373291015625,.97216796875,-.102294921875,.047607421875,-.026611328125,.014892578125,-.00830078125)
  private val b=doubleArrayOf(-.0291748046875,.029296875,-.0517578125,.089111328125,-.16650390625,.465087890625,.77978515625,-.2003173828125,.1015625,-.0582275390625,.0330810546875,-.0189208984375)
  private val coefficients=arrayOf(a,b,b.reversedArray(),a.reversedArray())
 }
}
