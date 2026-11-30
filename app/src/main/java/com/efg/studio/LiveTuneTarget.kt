package com.efg.studio
import kotlin.math.abs

/** Musical note hysteresis, one vote per detected window (not per audio block). */
internal class LiveTuneTarget {
 private var note:Int?=null
 private var pending:Int?=null
 private var votes=0
 private var lastFrame=Long.MIN_VALUE
 private var root=-1
 private var scale:TuneCorrection.Scale?=null
 private var fast=false
 private var excluded=0
 fun reset(){note=null;pending=null;votes=0;lastFrame=Long.MIN_VALUE;root=-1;scale=null;fast=false;excluded=0}
 fun update(p:LivePitchTracker.Reading?,settings:TuneCorrection.Settings):Int? {
  if(p==null||!p.midi.isFinite()||p.confidence<.78){reset();return null}
  val rapid=settings.speedMs<=15f
  if(root!=settings.root||scale!=settings.scale||fast!=rapid||excluded!=settings.excluded){reset();root=settings.root;scale=settings.scale;fast=rapid;excluded=settings.excluded}
  if(p.inputFrame==lastFrame)return note
  lastFrame=p.inputFrame
  val candidate=TuneCorrection.targetMidi(p.midi,settings)
  val old=note
  if(old==null||rapid||abs(p.midi-old)>1.5){note=candidate;pending=null;votes=0;return note}
  if(candidate==old||abs(p.midi-old)-abs(p.midi-candidate)<=.20){pending=null;votes=0;return old}
  if(pending==candidate)votes++ else{pending=candidate;votes=1}
  if(votes>=2){note=candidate;pending=null;votes=0}
  return note
 }
}
