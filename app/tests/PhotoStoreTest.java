package com.mdovideo.rifornimento;
import java.io.*;
import java.nio.file.*;
public class PhotoStoreTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  Path tmp=Files.createTempDirectory("photo-store-test");
  File source=tmp.resolve("source.jpg").toFile(),credit=tmp.resolve("credit.txt").toFile(),root=tmp.resolve("permanent").toFile();
  Files.write(source.toPath(),new byte[]{1,2,3});Files.write(credit.toPath(),new byte[]{4,5});
  File[] first=PhotoStore.persist(root,"same-model-and-color",source,credit);
  check(PhotoStore.valid(first[0],first[1]),"complete pair");
  source.delete();credit.delete();
  File[] still=PhotoStore.persist(root,"same-model-and-color",source,credit);
  check(still[0].equals(first[0])&&Files.readAllBytes(still[0].toPath())[0]==1,"cache cleared, photo remains");
  Files.write(source.toPath(),new byte[]{9});Files.write(credit.toPath(),new byte[]{8});
  File[] unchanged=PhotoStore.persist(root,"same-model-and-color",source,credit);
  check(Files.readAllBytes(unchanged[0].toPath())[0]==1,"refresh does not replace good image");
  check(Files.readAllBytes(PhotoStore.persist(root,"different-color",source,credit)[0].toPath())[0]==9,"different color independent");
  credit.delete();boolean failed=false;
  try{PhotoStore.persist(root,"missing-credit",source,credit);}catch(IOException expected){failed=true;}
  check(failed&&!new File(root,"missing-credit").exists(),"no partial publish");
  System.out.println("Permanent photo storage tests OK");
 }
}
