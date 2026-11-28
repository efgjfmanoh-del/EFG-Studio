package com.efg.studio
data class DrumSettings(val pattern:List<List<Boolean>>,val bars:Int=2,val swing:Float=0f,val velocity:List<Int> = List(4){100}){
 fun encode()=pattern.flatten().joinToString(""){if(it)"1" else "0"}+";"+bars+";"+swing+";"+velocity.joinToString(",")
 companion object{
  fun initial()=DrumSettings(List(4){v->List(16){s->when(v){0->s==0||s==8;1->s==4||s==12;2->s%2==0;else->false}}})
  fun decode(raw:String?):DrumSettings=runCatching{
   val p=raw.orEmpty().split(";");require(p.size==4&&p[0].length==64&&p[0].all{it=='0'||it=='1'})
   val bars=p[1].toInt();val swing=p[2].toFloat();val vel=p[3].split(",").map{it.toInt()}
   require(bars in 1..8&&swing.isFinite()&&swing in 0f.. .45f&&vel.size==4&&vel.all{it in 1..127})
   DrumSettings(List(4){v->List(16){s->p[0][v*16+s]=='1'}},bars,swing,vel)
  }.getOrElse{initial()}
 }
}
