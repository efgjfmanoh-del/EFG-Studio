package com.efg.studio
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
class LabReleaseCatalogTest {
 private fun r(tag:String,draft:Boolean=false,pre:Boolean=true,complete:Boolean=true)=JSONObject().put("tag_name",tag).put("draft",draft).put("prerelease",pre).put("assets",JSONArray().put(JSONObject().put("name","update.json").put("state","uploaded")).apply{if(complete)put(JSONObject().put("name","EFG-Studio-Lab.apk").put("state","uploaded"))})
 @Test fun ignoresOfficialAndFindsLabAcrossPages(){
  val first=JSONArray();repeat(100){first.put(r("studio-qa-v"+(200+it)))}
  assertNull(LabReleaseCatalog.best(first,61,null))
  val second=JSONArray().put(r("studio-lab-v62")).put(r("studio-lab-v65",draft=true)).put(r("studio-lab-v66",pre=false)).put(r("studio-lab-v67",complete=false))
  val best=LabReleaseCatalog.best(second,61,null)
  assertEquals("studio-lab-v62",best)
  assertEquals("studio-lab-v62",LabReleaseCatalog.best(JSONArray().put(r("studio-lab-v61")),61,best))
  assertEquals("studio-lab-v64",LabReleaseCatalog.best(JSONArray().put(r("studio-lab-v64")),61,best))
 }
}
