"""Validate beta catalog rows and reject an obvious coverage regression."""
import pathlib,sys,zipfile,math
root=pathlib.Path(sys.argv[1])
def count(raw,name):
    n=[0]*4
    for line in raw.decode('utf-8').splitlines():
        a=line.split('\t')
        if name=='tanks.tsv':
            assert len(a)==7 and a[0].strip()
            start,end,cc,hp,f=map(int,a[1:6]); v=float(a[6])
            assert 1880<=start<=end<=2200 and cc>0 and hp>0 and f in range(4) and (1 if f==3 else 5 if f==2 else 10)<=v<=(100 if f==3 else 250)
        else:
            assert len(a)==3 and a[1].strip()
            f=int(a[0]);v=float(a[2])
            assert f in range(4) and math.isfinite(v) and 0<v<20
        n[f]+=1
    return n
for name in ('tanks.tsv','aci2026.tsv'):
    current=count((root/name).read_bytes(),name)
    assert sum(current)>=(1000 if name=='tanks.tsv' else 1)
    if len(sys.argv)>2:
        with zipfile.ZipFile(sys.argv[2]) as previous: old=count(previous.read(name),name)
        assert all(a>=b for a,b in zip(current,old)),f'{name}: coverage regression {current} < {old}'
    print(name,current)
