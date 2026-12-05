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
 private static final java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(3);
 private static final Map<String,Long> misses=Collections.synchronizedMap(new HashMap<String,Long>());
 private static final Object[] locks=new Object[32];
 static{for(int i=0;i<locks.length;i++)locks[i]=new Object();}
 static void retry(){misses.clear();}
 private static final Map<String,String> failures=Collections.synchronizedMap(new HashMap<String,String>());
 private static String safeError(Exception e){return e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
 private static final String COMMONS="https://commons.wikimedia.org/w/api.php";
 private static final String INFO="&prop=imageinfo%7Ccategories&cllimit=40&iiprop=url%7Cextmetadata&iiurlwidth=330&iiextmetadatafilter=LicenseShortName%7CArtist%7CLicenseUrl%7CImageDescription%7CCategories%7CDateTimeOriginal";
 static String colorName(int color){return PhotoColor.label(color);}
 private static String modelFamily(String car){return Ui.shortVehicle(car).replaceFirst("(?i)\\s+\\d[.,]\\d+\\s*(?:L\\b|\\s|$).*","").trim();}
 private static int era(String car,String details){return PhotoEra.era(modelFamily(car),PhotoEra.firstYear(details));}
 private static String cacheKey(int color,String car,String details){return key((era(car,details)==2021&&color==2?"v10 ":era(car,details)>0?"v9 ":color==0?"v6 ":"v8 ")+color+" "+car+" "+details);}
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
 static void load(final Activity a,final LinearLayout row,final String car,final String details,TextView status){
  if(row.getChildAt(0) instanceof ImageView){
   ImageView view=(ImageView)row.getChildAt(0);
   view.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a,64),Ui.dp(a,44)));
   bind(a,view,Garage.active(a),car,details,status);
  }
 }
 static void bind(final Activity a,final ImageView view,final String id,final String car,final String details){bind(a,view,id,car,details,null);}
 static void bind(final Activity a,final ImageView view,final String id,final String car,final String details,final TextView status){
  if(car==null||car.trim().isEmpty())return;
  final int color=Math.max(0,Math.min(10,Garage.profile(a,id).getInt("color:"+car,0)));
  final String token=id+"|"+car+"|"+details+"|"+color;
  view.setTag(token);view.setContentDescription("Immagine indicativa di "+Ui.shortVehicle(car));
  view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
  if(status!=null){status.setText(color==0?"":"Colore: "+colorName(color)+" · ricerca foto");status.setVisibility(color==0?android.view.View.GONE:android.view.View.VISIBLE);}
  pool.execute(()->{
   try{
    File[] pair=resolve(a.getApplicationContext(),id,car,details,color,false);
    if(pair==null){photoStatus(a,view,token,status,era(car,details)>0?"Foto della serie non trovata":color==0?"Foto non disponibile":"Colore: "+colorName(color)+" · foto non trovata");return;}
    Bitmap bmp=BitmapFactory.decodeFile(pair[0].getPath());if(bmp==null)return;
    String[] lines=pair.length==1?new String[]{"Foto personale · salvata sul dispositivo"}:new String(read(new FileInputStream(pair[1]),20000),"UTF-8").split("\n",3);
    boolean own=pair.length==1;
    boolean simulated=!own&&lines[0].contains("colore simulato");
    boolean verified=color>0&&!own&&!simulated&&pair[0].getName().equals(cacheKey(color,car,details)+".jpg")&&!lines[0].contains("colore non corrispondente");
    String message=own?"Foto personale":simulated?"Colore: "+colorName(color)+" · simulato":color==0?(era(car,details)>0?"Serie compatibile · foto indicativa":""):lines[0].contains("colore non corrispondente")?"Serie corretta · colore diverso":verified?"Colore: "+colorName(color)+(lines[0].contains("tonalità vicina")?" · tonalità vicina":" · da descrizione foto"):"Colore: "+colorName(color)+" · foto indicativa";
    if(color>0&&!own&&!verified&&!simulated)lines[0]+=" · colore scelto non verificato ("+colorName(color)+")";
    display(a,view,token,bmp,lines);
    photoStatus(a,view,token,status,message);
   }catch(Exception e){android.util.Log.w("Rifornimento","Foto veicolo non disponibile",e);}
  });
 }
 private static void photoStatus(Activity a,ImageView view,String token,TextView status,String message){
  if(status==null)return;
  a.runOnUiThread(()->{if(!a.isFinishing()&&!a.isDestroyed()&&token.equals(view.getTag())){status.setText(message);status.setVisibility(message.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);}});
 }
 private static File[] resolve(android.content.Context ctx,String id,String car,String details,int color,boolean force){
  File own=personal(ctx,id,car,details);if(own.isFile())return new File[]{own};
  String key=cacheKey(color,car,details),previous=key((color==0?"v5 ":"v7 ")+color+" "+car+" "+details);
  File image=new File(ctx.getCacheDir(),key+".jpg"),credit=new File(ctx.getCacheDir(),key+".txt");
  File oldImage=new File(ctx.getCacheDir(),previous+".jpg"),oldCredit=new File(ctx.getCacheDir(),previous+".txt");
  synchronized(locks[(key.hashCode()&0x7fffffff)%locks.length]){
   if(force||!image.isFile()||!credit.isFile()){
    Long miss=misses.get(key);
    if(force||miss==null||System.currentTimeMillis()-miss>=300000){
     File fresh=null,attribution=null;
     try{
      fresh=File.createTempFile("photo-refresh-",".jpg",ctx.getCacheDir());
      attribution=File.createTempFile("photo-refresh-",".txt",ctx.getCacheDir());
      if(search(car,details,color,fresh,attribution)){
       if(!fresh.renameTo(image)||!attribution.renameTo(credit))throw new IOException("Cache non aggiornata");
       misses.remove(key);failures.remove(key);
      }else{misses.put(key,System.currentTimeMillis());failures.put(key,"Nessuna immagine libera corrispondente");}
     }catch(Exception e){misses.put(key,System.currentTimeMillis());failures.put(key,safeError(e));android.util.Log.w("Rifornimento","Ricerca foto",e);}
     finally{if(fresh!=null)fresh.delete();if(attribution!=null)attribution.delete();}
    }
   }
   if(image.isFile()&&credit.isFile())return new File[]{image,credit};
   if(era(car,details)>0)return null; // No old, unvalidated generation fallback.
   if(oldImage.isFile()&&oldCredit.isFile())return new File[]{oldImage,oldCredit};
   if(color>0){
    for(String version:new String[]{"v6 "+color+" ","v5 "+color+" ","v6 0 ","v5 0 "}){
     String fallback=key(version+car+" "+details);
     File f=new File(ctx.getCacheDir(),fallback+".jpg"),creditFallback=new File(ctx.getCacheDir(),fallback+".txt");
     if(f.isFile()&&creditFallback.isFile())return new File[]{f,creditFallback};
    }
   }
   return null;
  }
 }
 private static boolean search(String car,String details,int color,File image,File credit)throws Exception{
     Exception networkFailure=null;
     String year=""; java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:19|20)[0-9]{2}").matcher(details); if(m.find())year=m.group();
     String model=modelFamily(car);
     if(model.isEmpty())model=car;
     // Preserve numeric model names (208, 500, A3 etc.), never search a brand alone.
     if(model.split("\\s+").length<2)throw new IOException("Modello non identificabile");
     String generation="";
     if(model.equalsIgnoreCase("Fiat Panda") && !year.isEmpty()){
      int y=Integer.parseInt(year);
      generation=y>=2012?"319":y>=2003?"169":"141";
     }
     int era=PhotoEra.era(model,PhotoEra.firstYear(details));
     boolean saved=false;
     // Prefer the model article's freely licensed lead image; verify its Commons
     // file metadata independently. Known generation and preferred color are
     // attempted with the existing search first, rather than silently ignoring them.
     if(era==0&&generation.isEmpty()&&color==0)saved=articlePhoto(model,image,credit);
     String[] queries=generation.isEmpty()?new String[]{model+" "+year+" front",model+" "+year,model+" front",model}:new String[]{model+" "+generation+" front",model+" "+generation,model+" "+year};
     // Exact color first; gray/silver only as an explicitly labelled second pass.
     for(int wanted:PhotoEra.colorPriorities(color,era)){
      if(saved)break;
      // The exact MY21 image is a licensed reference. If there is no real
      // black photo with evidence of this facelift, show a labelled preview.
      if(era==2021&&color==2&&wanted==0){
       try{saved=blackYpsilonPreview(image,credit);}catch(Exception ex){if(ex instanceof IOException)networkFailure=ex;}
       break; // Do not silently show a blue or wrong-generation photo.
      }
      List<String> urls=new ArrayList<String>();
      for(String query:queries){
       urls.add(COMMONS+"?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit="+(color==0?15:35)+INFO+"&gsrsearch="+URLEncoder.encode(PhotoColor.query(query,wanted)+" filetype:bitmap","UTF-8"));
      }
      if(era==2021){
       urls.add(0,COMMONS+"?action=query&format=json"+INFO+"&titles="+URLEncoder.encode("File:Lancia Ypsilon MY\'21.jpg","UTF-8"));
       urls.add(1,COMMONS+"?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=35"+INFO+"&gsrsearch="+URLEncoder.encode(PhotoColor.query(model+" 2021 facelift",wanted)+" filetype:bitmap","UTF-8"));
      }
      if(wanted>0||era>0){
       // A model's Commons category includes images with color only in categories,
       // not in the file title or full-text search index.
       urls.add(0,COMMONS+"?action=query&format=json&generator=categorymembers&gcmnamespace=6&gcmtype=file&gcmlimit=50"+INFO+"&gcmtitle="+URLEncoder.encode("Category:"+PhotoEra.category(model,era),"UTF-8"));
      }
      for(String url:urls){
       if(saved)break;
       try{
        JSONObject pages=pages(url);
        ArrayList<JSONObject> results=new ArrayList<JSONObject>();
        for(Iterator<String> it=pages.keys();it.hasNext();)results.add(pages.getJSONObject(it.next()));
        Collections.sort(results,(x,y)->Integer.compare(x.optInt("index",999),y.optInt("index",999)));
        for(JSONObject page:results){
         try{
          JSONObject info=page.getJSONArray("imageinfo").getJSONObject(0),meta=info.getJSONObject("extmetadata");
          String title=page.optString("title").toLowerCase(Locale.ROOT);
          if(title.matches(".*\\b(interior|engine|logo|dashboard|wheel|brochure|badge|rear|wordmark)\\b.*"))continue;
          String evidence=(title+" "+val(meta,"ImageDescription")+" "+val(meta,"Categories")).toLowerCase(Locale.ROOT);
          JSONArray categories=page.optJSONArray("categories");
          if(categories!=null)for(int i=0;i<categories.length();i++){JSONObject cat=categories.optJSONObject(i);if(cat!=null)evidence+=" "+cat.optString("title").toLowerCase(Locale.ROOT);}
          boolean match=true;
          for(String word:model.toLowerCase(Locale.ROOT).split("\\s+"))if(!java.util.regex.Pattern.compile("(?<![a-z0-9])"+java.util.regex.Pattern.quote(word)+"(?![a-z0-9])").matcher(evidence).find()){match=false;break;}
          if(!match)continue;
          if(!generation.isEmpty()&&!java.util.regex.Pattern.compile("\\b"+generation+"\\b").matcher(evidence).find())continue;
          if(!PhotoEra.compatible(era,title,val(meta,"ImageDescription"),val(meta,"DateTimeOriginal")))continue;
          if(!PhotoColor.matches(wanted,evidence))continue;
          String note=wanted==color?"":wanted==0?" · colore non corrispondente":" · tonalità vicina ("+PhotoColor.label(wanted)+")";
          if(saveLicensed(info,image,credit,note)){saved=true;break;}
         }catch(Exception ex){if(ex instanceof IOException)networkFailure=ex;}
        }
       }catch(Exception ex){if(ex instanceof IOException)networkFailure=ex;}
      }
     }
     // Never use an unfiltered article image as a verified color match.
     if(!saved&&networkFailure!=null)throw networkFailure;
     return saved;
 }
 private static boolean refreshing;
 static void refreshOne(final Activity a,final String id,final String car,final String details,Runnable done){
  final android.content.Context ctx=a.getApplicationContext();
  final int color=Math.max(0,Math.min(10,Garage.profile(ctx,id).getInt("color:"+car,0)));
  pool.execute(()->{
   File[] result=resolve(ctx,id,car,details,color,true);
   final String failure=failures.get(cacheKey(color,car,details));
   a.runOnUiThread(()->{
    if(a.isFinishing()||a.isDestroyed())return;
    boolean matched=result!=null&&(result.length==1||color==0||result[0].getName().equals(cacheKey(color,car,details)+".jpg"));
    if(matched&&color>0&&result.length>1)try{matched=!new String(read(new FileInputStream(result[1]),20000),"UTF-8").contains("colore non corrispondente");}catch(Exception e){matched=false;}
    boolean simulated=false;
    if(matched&&result.length>1)try{simulated=new String(read(new FileInputStream(result[1]),20000),"UTF-8").contains("colore simulato");}catch(Exception ignored){}
    Toast.makeText(a,simulated?"Anteprima colore nero disponibile · foto modificata":matched?"Immagine disponibile":color>0?"Foto "+colorName(color)+" non verificata"+(result!=null?" · mantenuta foto indicativa":""):failure!=null?"Foto: "+failure:"Nessuna immagine disponibile",Toast.LENGTH_LONG).show();
    done.run();
   });
  });
 }
 static void refreshGarage(final Activity a,boolean force,Runnable done){
  synchronized(CarPhoto.class){if(refreshing){if(force)Toast.makeText(a,"Aggiornamento foto già in corso",Toast.LENGTH_SHORT).show();return;}refreshing=true;}
  final android.content.Context ctx=a.getApplicationContext();
  final java.util.List<String> ids=Garage.ids(ctx);
  final java.util.concurrent.atomic.AtomicInteger remaining=new java.util.concurrent.atomic.AtomicInteger(ids.size()),available=new java.util.concurrent.atomic.AtomicInteger();
  for(String id:ids)pool.execute(()->{
   try{
    android.content.SharedPreferences profile=Garage.profile(ctx,id);
    String car=profile.getString("car",""),details=profile.getString("carDetails","");
    if(!car.isEmpty()&&resolve(ctx,id,car,details,Math.max(0,Math.min(10,profile.getInt("color:"+car,0))),force)!=null)available.incrementAndGet();
   }finally{
    if(remaining.decrementAndGet()==0){
     synchronized(CarPhoto.class){refreshing=false;}
     a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;
      if(force)Toast.makeText(a,available.get()+" / "+ids.size()+" auto con foto disponibile (anche in cache)",Toast.LENGTH_LONG).show();
      done.run();
     });
    }
   }
  });
 }
 private static JSONObject pages(String url)throws Exception{
  return new JSONObject(new String(get(url,4000000),"UTF-8")).getJSONObject("query").getJSONObject("pages");
 }
 private static boolean articlePhoto(String model,File image,File credit){
  for(String language:new String[]{"it","en"}){
   try{
    String endpoint="https://"+language+".wikipedia.org/w/api.php?action=query&format=json&prop=pageimages%7Cpageprops&piprop=name&pilicense=free&redirects=1&titles="+URLEncoder.encode(model,"UTF-8");
    JSONObject results=pages(endpoint);
    for(Iterator<String> it=results.keys();it.hasNext();){
     JSONObject page=results.getJSONObject(it.next());JSONObject props=page.optJSONObject("pageprops");
     if(page.has("missing")||(props!=null&&props.has("disambiguation")))continue;
     String expected=VehicleCatalog.norm(model),actual=VehicleCatalog.norm(page.optString("title"));
     if(!actual.equals(expected)&&!actual.equals(expected+" automobile")&&!actual.equals(expected+" car"))continue;
     String filename=page.optString("pageimage");if(filename.isEmpty())continue;
     JSONObject files=pages(COMMONS+"?action=query&format=json"+INFO+"&titles="+URLEncoder.encode("File:"+filename,"UTF-8"));
     for(Iterator<String> fs=files.keys();fs.hasNext();){
      JSONObject file=files.getJSONObject(fs.next());
      if(!file.has("missing")&&saveLicensed(file.getJSONArray("imageinfo").getJSONObject(0),image,credit))return true;
     }
    }
   }catch(Exception ignored){}
  }return false;
 }
 private static boolean blackYpsilonPreview(File image,File credit)throws Exception{
  String filename="File:Lancia Ypsilon MY'21.jpg";
  JSONObject result=pages(COMMONS+"?action=query&format=json"+INFO+"&titles="+URLEncoder.encode(filename,"UTF-8"));
  for(Iterator<String> it=result.keys();it.hasNext();){
   JSONObject page=result.getJSONObject(it.next());
   if(!filename.equals(page.optString("title")))continue;
   JSONObject info=page.getJSONArray("imageinfo").getJSONObject(0),meta=info.getJSONObject("extmetadata");
   if(!PhotoEra.compatible(2021,page.optString("title"),val(meta,"ImageDescription"),val(meta,"DateTimeOriginal")))continue;
   if(!"CC BY-SA 4.0".equals(val(meta,"LicenseShortName"))||!val(meta,"Artist").contains("Andrea Ciolli"))continue;
   if(saveLicensed(info,image,credit," · colore simulato (blu originale, carrozzeria resa nera)",true))return true;
  }
  return false;
 }
 private static boolean saveLicensed(JSONObject info,File image,File credit)throws Exception{return saveLicensed(info,image,credit,"");}
 private static boolean saveLicensed(JSONObject info,File image,File credit,String note)throws Exception{return saveLicensed(info,image,credit,note,false);}
 private static boolean saveLicensed(JSONObject info,File image,File credit,String note,boolean recolor)throws Exception{
  JSONObject meta=info.getJSONObject("extmetadata");
  String license=val(meta,"LicenseShortName"),author=val(meta,"Artist"),licenseUrl=val(meta,"LicenseUrl");
  if(!(license.matches("CC BY(?:-SA)? [1-4]\\.[05](?: .*)?")||license.equals("CC0")||license.equals("Public domain")))return false;
  if(license.startsWith("CC BY")&&(author.isEmpty()||licenseUrl.isEmpty()))return false;
  byte[] bytes=get(info.getString("thumburl"),3000000);
  Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(bmp==null)return false;
  if(recolor){
   int w=bmp.getWidth(),h=bmp.getHeight();
   // This hand-reviewed mask is valid only for the specific original composition.
   if(w<100||h<70||Math.abs((double)w/h-2135.0/1534.0)>.03){bmp.recycle();return false;}
   int[] pixels=new int[w*h];bmp.getPixels(pixels,0,w,0,0,w,h);
   int changed=PhotoPreview.blackYpsilon(pixels,w,h);
   if(changed<pixels.length*.025){bmp.recycle();return false;}
   Bitmap colored=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);bmp.recycle();bmp=colored;
  }
  File temp=File.createTempFile("car-image-",".tmp",image.getParentFile()),attribution=File.createTempFile("car-credit-",".tmp",image.getParentFile());
  try{
   try(FileOutputStream f=new FileOutputStream(temp)){if(!bmp.compress(Bitmap.CompressFormat.JPEG,90,f))return false;}
   try(FileOutputStream f=new FileOutputStream(attribution)){f.write((author+" · "+license+" · Wikimedia Commons · immagine indicativa, miniatura ridimensionata"+note+"\n"+info.getString("descriptionurl")+"\n"+licenseUrl).getBytes("UTF-8"));}
   if(!temp.renameTo(image)||!attribution.renameTo(credit)){image.delete();credit.delete();return false;}
   return true;
  }finally{temp.delete();attribution.delete();bmp.recycle();}
 }
 private static void display(Activity a,ImageView view,String token,Bitmap bmp,String[] lines){
  a.runOnUiThread(()->{
   if(a.isFinishing()||a.isDestroyed()||!token.equals(view.getTag()))return;
   view.clearColorFilter();view.setImageBitmap(bmp);view.setScaleType(ImageView.ScaleType.FIT_CENTER);view.setBackground(Ui.shape(a,Ui.CONTAINER_HIGHEST,8));view.setClipToOutline(true);view.setPadding(0,0,0,0);
   view.setOnLongClickListener(w->{android.app.AlertDialog.Builder d=new android.app.AlertDialog.Builder(a).setTitle("Immagine automobile").setMessage(lines[0]+(lines.length>2?"\n"+lines[2]:"")).setNegativeButton("Chiudi",null);
    if(lines.length>1)d.setPositiveButton("Fonte",(dialog,choice)->{try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(lines[1])));}catch(Exception ignored){}});
    d.show();return true;});
  });
 }
 private static String val(JSONObject o,String k){JSONObject v=o.optJSONObject(k);return v==null?"":Html.fromHtml(v.optString("value")).toString().trim();}
 private static byte[] get(String u,int limit)throws Exception{
  URL url=new URL(u);
  for(int hop=0;hop<5;hop++){
   if(!PhotoNetwork.allowed(url))throw new IOException("Origine foto non autorizzata: "+url.getHost());
   HttpURLConnection conn=(HttpURLConnection)url.openConnection();conn.setInstanceFollowRedirects(false);
   conn.setConnectTimeout(6000);conn.setReadTimeout(8000);
   conn.setRequestProperty("User-Agent","Rifornimento/1.73.3 (https://github.com/mdo-video/Rifornimento)");
   try{
    int code=conn.getResponseCode();
    if(code==301||code==302||code==303||code==307||code==308){
     String next=conn.getHeaderField("Location");if(next==null)throw new IOException("Redirect foto senza destinazione");
     url=new URL(url,next);continue;
    }
    if(code!=200)throw new IOException(url.getHost()+" · HTTP "+code);
    return read(conn.getInputStream(),limit);
   }finally{conn.disconnect();}
  }
  throw new IOException("Troppi redirect foto");
 }
 private static byte[] read(InputStream in,int limit)throws IOException{try(InputStream s=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1){if(out.size()+n>limit)throw new IOException();out.write(b,0,n);}return out.toByteArray();}}
}
