package com.mdovideo.rifornimento;
import java.io.*;
import java.util.UUID;
/** A successful pair remains available even when the network or Android cache fails. */
final class PhotoStore {
 static boolean valid(File image,File credit){
  return image.isFile()&&image.length()>0&&credit.isFile()&&credit.length()>0;
 }
 static synchronized File[] persist(File root,String key,File image,File credit)throws IOException{
  if(!root.isDirectory()&&!root.mkdirs()&&!root.isDirectory())throw new IOException("Archivio foto non disponibile");
  File target=new File(root,key),dst=new File(target,"photo.jpg"),txt=new File(target,"credit.txt");
  if(valid(dst,txt))return new File[]{dst,txt};
  if(!valid(image,credit))throw new IOException("Foto o crediti incompleti");
  File temp=new File(root,key+"-"+UUID.randomUUID());if(!temp.mkdir())throw new IOException("Archivio foto temporaneo");
  try{
   copy(image,new File(temp,"photo.jpg"));copy(credit,new File(temp,"credit.txt"));
   if(target.exists()){
    // A previous incomplete pair cannot be read as a valid photograph.
    dst.delete();txt.delete();if(!target.delete())throw new IOException("Archivio foto incompleto");
   }
   if(!temp.renameTo(target))throw new IOException("Salvataggio foto non riuscito");
   return new File[]{dst,txt};
  }finally{new File(temp,"photo.jpg").delete();new File(temp,"credit.txt").delete();temp.delete();}
 }
 private static void copy(File from,File to)throws IOException{
  try(InputStream in=new FileInputStream(from);FileOutputStream out=new FileOutputStream(to)){
   byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
   out.getFD().sync();
  }
 }
}
