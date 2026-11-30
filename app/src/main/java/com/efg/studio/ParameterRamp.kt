package com.efg.studio
/** Sample-clocked finite linear ramp. First value is immediate, subsequent edits are de-clicked.
 * No per-sample allocation; partition invariant for the same automation timestamps. */
internal class ParameterRamp(private val frames:Int){
 init{require(frames>0)}
 var value=0f;private set
 private var goal=0f;private var increment=0f;private var remaining=0;private var initialized=false
 fun target(next:Float){
  if(!next.isFinite())return
  if(!initialized){initialized=true;value=next;goal=next;return}
  if(next==goal)return
  goal=next;remaining=frames;increment=(goal-value)/frames
 }
 fun next():Float{
  if(remaining>0){remaining--;value=if(remaining==0)goal else value+increment}
  return value
 }
}
