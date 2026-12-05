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
 private static final Map<String,Long> misses=Collections.synchronizedMap(new HashMap<String,Long>());
 private static final String[] colors={"","white","black","grey","silver","red","blue","green","yellow","brown","orange"};
 private static String key(String value){return UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
 private static File personal(android.content.Context c,String id,String car,String details){return new File(c.getFilesDir(),"car-photo-"+key(id+" "+car+" "+details)+".jpg");}
 static boolean hasPersonal(android.content.Context c,String id,String car,String details){return personal(c,id,car,details).isFile();}
 static void removePersonal(android.content.Context c,String id,String car,String details){personal(c,id,car,details).delete();}
 static boolean importPersonal(android.content.Context c,String id,String car,String details,android.net.Uri uri)throws Exception{
  // Decode at a bounded size; don't retain original metadata or original URI.
  BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
  try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();BitmapFactory.decodeStream(in,null,opts);}
  if(opts.outWidth<=0||opts.outHeight<=0||opts.outWidth>50000||opts.outHeight>50000)throw new IOException("Immagine non valida");
  int sample=1;while(Math.max(opts.outWidth,opts.outHeight)/sample>1024)sample*=2;
  opts.inJustDecodeBounds=false;opts.inSampleSize=sample;
  Bitmap bitmap;try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();bitmap=BitmapFactory.decodeStream(in,null,opts);}
  if(bitmap==null)throw new IOException("Formato non supportato");
  File target=personal(c,id,car,details),tmp=File.createTempFile("photo-",".tmp",c.getFilesDir());
  try{try(FileOutputStream out=new FileOutputStream(tmp)){if(!bitmap.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("Salvataggio non riuscito");out.getFD().sync();}
   return tmp.renameTo(target);
  }finally{tmp.delete();bitmap.recycle();}
 }
 static void load(final Activity a,final LinearLayout row,final String car,final String details){
  if(row.getChildAt(0) instanceof ImageView){
   ImageView view=(ImageView)row.getChildAt(0);
   view.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a,64),Ui.dp(a,44)));
   bind(a,view,Garage.active(a),car,details);
  }
 }
 static void bind(final Activity a,final ImageView view,final String id,final String car,final String details){
  if(car==null||car.trim().isEmpty())return;
  final int color=Math.max(0,Math.min(10,Garage.profile(a,id).getInt("color:"+car,0)));
  final String token=id+"|"+car+"|"+details+"|"+color;
  view.setTag(token);view.setContentDescription("Immagine indicativa di "+Ui.shortVehicle(car));
  view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  final File own=personal(a,id,car,details);
  final String key=key("v5 "+color+" "+car+" "+details);
  final File image=new File(a.getCacheDir(),key+".jpg"),credit=new File(a.getCacheDir(),key+".txt");
  pool.execute(new Runnable(){public void run(){
   try {
    if(own.isFile()){
     Bitmap ownBitmap=BitmapFactory.decodeFile(own.getPath());if(ownBitmap!=null){display(a,view,token,ownBitmap,new String[]{"Foto personale · salvata sul dispositivo"});return;}
    }
    if(!image.exists() || !credit.exists()){
     Long miss=misses.get(key); if(miss!=null && System.currentTimeMillis()-miss<3600000) return;
     String year=""; java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:19|20)[0-9]{2}").matcher(details); if(m.find())year=m.group();
     String model=Ui.shortVehicle(car).replaceFirst("(?i)\\s+\\d[.,]\\d+\\s*(?:L\\b|\\s|$).*","").trim();
     if(model.isEmpty())model=car;
     // Preserve numeric model names (208, 500, A3 etc.), never search a brand alone.
     if(model.split("\\s+").length<2)throw new IOException("Modello non identificabile");
     String generation="";
     if(model.equalsIgnoreCase("Fiat Panda") && !year.isEmpty()){
      int y=Integer.parseInt(year);
      generation=y>=2012?"319":y>=2003?"169":"141";
     }
     String[] queries=generation.isEmpty()?new String[]{model+" "+year+" automobile",model+" "+year,model+" automobile",model+" front"}:new String[]{model+" "+generation+" front",model+" "+generation,model+" "+year};
     boolean saved=false;
     for(String query:queries){
      try {
       String url="https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=12&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=320&gsrsearch="+URLEncoder.encode(query+" filetype:bitmap","UTF-8");
       JSONObject pages=new JSONObject(new String(get(url,4000000),"UTF-8")).getJSONObject("query").getJSONObject("pages");
       ArrayList<JSONObject> results=new ArrayList<JSONObject>();
       for(Iterator<String> it=pages.keys();it.hasNext();)results.add(pages.getJSONObject(it.next()));
       Collections.sort(results,new Comparator<JSONObject>(){public int compare(JSONObject x,JSONObject y){return Integer.compare(x.optInt("index",999),y.optInt("index",999));}});
       for(JSONObject page:results){
        try {
         String title=page.optString("title").toLowerCase(Locale.ROOT);
         if(title.contains("interior")||title.contains("engine")||title.contains("logo")||title.contains("dashboard")||title.contains("wheel"))continue;
         boolean match=true;for(String word:model.toLowerCase(Locale.ROOT).split("\\s+"))if(word.length()>1&&!java.util.regex.Pattern.compile("(?<![a-z0-9])"+java.util.regex.Pattern.quote(word)+"(?![a-z0-9])").matcher(title).find()){match=false;break;}if(!match)continue;
         JSONObject info=page.getJSONArray("imageinfo").getJSONObject(0), meta=info.getJSONObject("extmetadata");
         String evidence=(title+" "+val(meta,"ImageDescription")+" "+val(meta,"Categories")).toLowerCase(Locale.ROOT);
         if(!generation.isEmpty()){if(!java.util.regex.Pattern.compile("\\b"+generation+"\\b").matcher(evidence).find())continue;}// Generic model fallback is explicitly indicative; it is not evidence of exact trim or year.
         if(color>0&&!evidence.contains(colors[color])&&query.equals(queries[0]))continue;
         String license=val(meta,"LicenseShortName"), author=val(meta,"Artist"), licenseUrl=val(meta,"LicenseUrl");
         if(!(license.matches("CC BY(?:-SA)? [1-4]\\.[05](?: .*)?")||license.equals("CC0")||license.equals("Public domain")))continue;
         if(license.startsWith("CC BY")&&(author.isEmpty()||licenseUrl.isEmpty()))continue;
         byte[] bytes=get(info.getString("thumburl"),3000000);
         Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bmp==null)continue;
         try(FileOutputStream f=new FileOutputStream(image)){bmp.compress(Bitmap.CompressFormat.JPEG,90,f);}
         try(FileOutputStream f=new FileOutputStream(credit)){f.write((author+" · "+license+" · Wikimedia Commons · immagine indicativa, miniatura ridimensionata\n"+info.getString("descriptionurl")+"\n"+licenseUrl).getBytes("UTF-8"));}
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
    display(a,view,token,bmp,lines);
   }catch(Exception e){misses.put(key,System.currentTimeMillis());}
  }});
 }
 private static void display(Activity a,ImageView view,String token,Bitmap bmp,String[] lines){
  a.runOnUiThread(()->{
   if(a.isFinishing()||a.isDestroyed()||!view.isAttachedToWindow()||!token.equals(view.getTag()))return;
   view.clearColorFilter();view.setImageBitmap(bmp);view.setScaleType(ImageView.ScaleType.FIT_CENTER);view.setBackground(null);
   view.setOnLongClickListener(w->{android.app.AlertDialog.Builder d=new android.app.AlertDialog.Builder(a).setTitle("Immagine automobile").setMessage(lines[0]+(lines.length>2?"\n"+lines[2]:"")).setNegativeButton("Chiudi",null);
    if(lines.length>1)d.setPositiveButton("Fonte",(dialog,choice)->{try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(lines[1])));}catch(Exception ignored){}});
    d.show();return true;});
  });
 }
 private static String val(JSONObject o,String k){JSONObject v=o.optJSONObject(k);return v==null?"":Html.fromHtml(v.optString("value")).toString().trim();}
 private static byte[] get(String u,int limit)throws Exception{URL url=new URL(u);if(!"https".equals(url.getProtocol())||!Arrays.asList("commons.wikimedia.org","upload.wikimedia.org").contains(url.getHost().toLowerCase(Locale.ROOT)))throw new IOException("Origine immagine non autorizzata");HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","Rifornimento/1.20 (https://github.com/mdo-video/Rifornimento)");try{return read(c.getInputStream(),limit);}finally{c.disconnect();}}
 private static byte[] read(InputStream in,int limit)throws IOException{try(InputStream s=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1){if(out.size()+n>limit)throw new IOException();out.write(b,0,n);}return out.toByteArray();}}
}
