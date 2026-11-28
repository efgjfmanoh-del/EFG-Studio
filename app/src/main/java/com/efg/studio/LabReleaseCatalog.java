package com.efg.studio;
import org.json.*;
/** Only published Lab releases with both required assets are candidates. */
final class LabReleaseCatalog {
 static final String PREFIX="studio-lab-v", APK="EFG-Studio-Lab.apk";
 static String best(JSONArray releases,long installed,String prior)throws JSONException{
  long best=prior==null?installed:Long.parseLong(prior.substring(PREFIX.length()));
  String tag=prior;
  for(int i=0;i<releases.length();i++){
   JSONObject r=releases.getJSONObject(i);String t=r.optString("tag_name");
   if(r.optBoolean("draft")||!r.optBoolean("prerelease")||!t.matches(PREFIX+"[0-9]{1,10}"))continue;
   long code=Long.parseLong(t.substring(PREFIX.length()));
   if(code<=best||code>Integer.MAX_VALUE)continue;
   JSONArray assets=r.optJSONArray("assets");boolean manifest=false,apk=false;
   if(assets!=null)for(int j=0;j<assets.length();j++){JSONObject z=assets.getJSONObject(j);if(!"uploaded".equals(z.optString("state")))continue;manifest|="update.json".equals(z.optString("name"));apk|=APK.equals(z.optString("name"));}
   if(manifest&&apk){best=code;tag=t;}
  }
  return tag;
 }
}
