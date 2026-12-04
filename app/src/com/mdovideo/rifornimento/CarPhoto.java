package com.mdovideo.rifornimento;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.*;
import android.text.Html;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

final class CarPhoto {
 private static final java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newSingleThreadExecutor();
 private static final Set<String> pending=Collections.synchronizedSet(new HashSet<String>());
 private static final Map<String,Long> misses=Collections.synchronizedMap(new HashMap<String,Long>());
 static void load(final Activity a, final LinearLayout row, final String car, final String details) {
  if(!(row.getChildAt(0) instanceof ImageView))return;
  final ImageView view=(ImageView)row.getChildAt(0);
  final int color=Math.max(0,Math.min(10,Prefs.carColor(a)));
  final String[] colors={"","white","black","grey","silver","red","blue","green","yellow","brown","orange"};
  final String[] names={"Qualsiasi","Bianco","Nero","Grigio","Argento","Rosso","Blu","Verde","Giallo","Marrone","Arancione"};
  view.setContentDescription("Scegli colore auto");
  view.setOnClickListener(new android.view.View.OnClickListener(){public void onClick(android.view.View w){new android.app.AlertDialog.Builder(a).setTitle("Colore automobile").setSingleChoiceItems(names,Prefs.carColor(a),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){Prefs.setCarColor(a,n);d.dismiss();view.setImageResource(R.drawable.i_car);view.setColorFilter(new int[]{Ui.MUTED,0xffeeeeee,0xff222222,0xff888888,0xffbbbbbb,0xffe34b4b,0xff4488ee,0xff44aa66,0xffeebb33,0xff996644,0xffee8833}[n]);view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);load(a,row,car,details);}}).setNegativeButton("Annulla",null).show();}});
  final String key=UUID.nameUUIDFromBytes(("v5 "+color+" "+car+" "+details).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
  final File image=new File(a.getCacheDir(),key+".jpg"), credit=new File(a.getCacheDir(),key+".txt");
  if(!pending.add(key))return;
  pool.execute(new Runnable(){public void run(){
   try {
    if(!image.exists() || !credit.exists()){
     Long miss=misses.get(key); if(miss!=null && System.currentTimeMillis()-miss<3600000) return;
     String year=""; java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:19|20)[0-9]{2}").matcher(details); if(m.find())year=m.group();
     String model=car.replaceFirst("(?i)\\s+(?:[0-9]+(?:[.,][0-9]+)?\\s*(?:L\\b|[0-9]{2,}\\b)|[0-9]+(?:[.,][0-9]+)?\\s+|Turbo\\b|Hybrid\\b|Electric\\b).*","").trim();
     if(model.isEmpty())model=car;
     String generation="";
     if(model.equalsIgnoreCase("Fiat Panda") && !year.isEmpty()){
      int y=Integer.parseInt(year);
      generation=y>=2012?"319":y>=2003?"169":"141";
     }
     if(year.isEmpty())throw new IOException("Missing model year");
     String[] queries=generation.isEmpty()?new String[]{model+" "+year+" automobile",model+" "+year}:new String[]{model+" "+generation+" front",model+" "+generation,model+" "+year};
     boolean saved=false;
     for(String query:queries){
      try {
       String url="https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=12&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=320&gsrsearch="+URLEncoder.encode(query+" "+colors[color]+" filetype:bitmap","UTF-8");
       JSONObject pages=new JSONObject(new String(get(url,4000000),"UTF-8")).getJSONObject("query").getJSONObject("pages");
       ArrayList<JSONObject> results=new ArrayList<JSONObject>();
       for(Iterator<String> it=pages.keys();it.hasNext();)results.add(pages.getJSONObject(it.next()));
       Collections.sort(results,new Comparator<JSONObject>(){public int compare(JSONObject x,JSONObject y){return Integer.compare(x.optInt("index",999),y.optInt("index",999));}});
       for(JSONObject page:results){
        try {
         String title=page.optString("title").toLowerCase(Locale.ROOT);
         if(title.contains("interior")||title.contains("engine")||title.contains("logo")||title.contains("dashboard")||title.contains("wheel"))continue;
         boolean match=true;for(String word:model.toLowerCase(Locale.ROOT).split("\\s+"))if(word.length()>1&&!title.contains(word)){match=false;break;}if(!match)continue;
         JSONObject info=page.getJSONArray("imageinfo").getJSONObject(0), meta=info.getJSONObject("extmetadata");
         String evidence=(title+" "+val(meta,"ImageDescription")+" "+val(meta,"Categories")).toLowerCase(Locale.ROOT);
         if(!generation.isEmpty()){if(!java.util.regex.Pattern.compile("\\b"+generation+"\\b").matcher(evidence).find())continue;}else if(!java.util.regex.Pattern.compile("\\b"+year+"\\b").matcher(title+" "+val(meta,"ImageDescription")).find())continue;
         if(color>0&&!evidence.contains(colors[color]))continue;
         String license=val(meta,"LicenseShortName"), author=val(meta,"Artist"), licenseUrl=val(meta,"LicenseUrl");
         if(!(license.startsWith("CC BY")||license.equals("CC0")||license.equals("Public domain")))continue;
         if(license.startsWith("CC BY")&&(author.isEmpty()||licenseUrl.isEmpty()))continue;
         byte[] bytes=get(info.getString("thumburl"),3000000);
         Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bmp==null)continue;
         try(FileOutputStream f=new FileOutputStream(image)){bmp.compress(Bitmap.CompressFormat.JPEG,90,f);}
         try(FileOutputStream f=new FileOutputStream(credit)){f.write((author+" · "+license+" · Wikimedia Commons\n"+info.getString("descriptionurl")+"\n"+licenseUrl).getBytes("UTF-8"));}
         saved=true;break;
        }catch(Exception ignored){}
       }
       if(saved)break;
      }catch(Exception ignored){}
     }
     if(!saved)throw new IOException("No suitable vehicle photo");
    }
    final Bitmap bmp=BitmapFactory.decodeFile(image.getPath());if(bmp==null)throw new IOException();
    final String[] lines=new String(read(new FileInputStream(credit),20000),"UTF-8").split("\n",3);
    a.runOnUiThread(new Runnable(){public void run(){
     if(a.isFinishing()||a.isDestroyed()||!view.isAttachedToWindow()||color!=Prefs.carColor(a)||!car.equals(Prefs.carModel(a).trim())||!details.equals(Prefs.carDetails(a).trim()))return;
     try { view.clearColorFilter();view.setImageBitmap(bmp);view.setScaleType(ImageView.ScaleType.FIT_CENTER);
     view.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a,64),Ui.dp(a,44)));
     view.setBackground(null); view.setClipToOutline(false);
     view.setOnLongClickListener(new android.view.View.OnLongClickListener(){public boolean onLongClick(android.view.View w){new android.app.AlertDialog.Builder(a).setTitle("Crediti fotografia").setMessage(lines[0]+"\n"+(lines.length>2?lines[2]:"")).setPositiveButton("Fonte",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int n){if(lines.length>1)try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(lines[1])));}catch(Exception ignored){}}}).setNegativeButton("Chiudi",null).show();return true;}}); } catch(RuntimeException e){android.util.Log.w("Rifornimento","Photo display",e);}
    }});
   }catch(Exception e){misses.put(key,System.currentTimeMillis());}finally{pending.remove(key);}
  }});
 }
 private static String val(JSONObject o,String k){JSONObject v=o.optJSONObject(k);return v==null?"":Html.fromHtml(v.optString("value")).toString().trim();}
 private static byte[] get(String u,int limit)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setConnectTimeout(6000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","Rifornimento/1.20 (https://github.com/mdo-video/Rifornimento)");try{return read(c.getInputStream(),limit);}finally{c.disconnect();}}
 private static byte[] read(InputStream in,int limit)throws IOException{try(InputStream s=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1){if(out.size()+n>limit)throw new IOException();out.write(b,0,n);}return out.toByteArray();}}
}
