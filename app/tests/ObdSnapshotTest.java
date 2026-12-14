package com.mdovideo.rifornimento;
public class ObdSnapshotTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static ObdSnapshot sample(long t,double fuel){
        ObdSnapshot s=new ObdSnapshot(t);s.supported.add(0x2F);s.supported.add(0x05);s.supported.add(0x12);
        s.values.put(0x2F,fuel);s.sampled.put(0x2F,t);return s;
    }
    public static void main(String[] args){
        ObdSnapshot first=sample(1000,70);first.values.put(5,88.0);first.sampled.put(5,1000L);first.raw.put(0x12,"ABCD");first.sampled.put(0x12,1000L);
        ObdSnapshot last=ObdSnapshot.merge(first,sample(2000,50));
        ObdSnapshot read=ObdSnapshot.decode(last.encode());check(read!=null&&read.at==2000&&read.values.get(0x2F)==50.0&&read.values.get(5)==88.0&&read.sampled.get(5)==1000L&&"ABCD".equals(read.raw.get(0x12)));
        ObdSnapshot next=ObdSnapshot.merge(null,sample(3000,64));
        check(next.values.get(0x2F)==64.0&&!next.values.containsKey(5)&&next.raw.isEmpty());
        check(ObdSnapshot.merge(last,null)==last);
        check(ObdSnapshot.decode("1|1000\n47|N|1000|NaN\n")==null);
        check(ObdSnapshot.decode("1|1000\n47|N|1001|50\n")==null);
        check(ObdSnapshot.decode("1|1000\n47|N|1000|50\n47|N|1000|51\n")==null);
        check(ObdSnapshot.decode("bad")==null);
        for(int i=0;i<10000;i++)last=ObdSnapshot.merge(last,sample(3000+i,50));
        check(last.encode().length()<200&&last.values.size()==2&&last.raw.size()==1);
        System.out.println("OBD single snapshot tests passed");
    }
}
