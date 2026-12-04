import csv, io, json, pathlib, urllib.request, re
BASE='https://www.mimit.gov.it/images/exportCSV/'
def read(name):
    req=urllib.request.Request(BASE+name,headers={'User-Agent':'Rifornimento Web/1.0'})
    with urllib.request.urlopen(req,timeout=120) as r: raw=r.read(80000000)
    text=raw.decode('utf-8-sig')
    lines=text.splitlines()
    while lines and not lines[0].strip(): lines.pop(0)
    date=''
    if lines[0].lower().startswith('estrazione'): date=lines.pop(0)
    delim='|' if '|' in lines[0] else ';' if ';' in lines[0] else ','
    reader=csv.DictReader(io.StringIO('\n'.join(lines)),delimiter=delim)
    return date,[{k.strip().lower():v for k,v in row.items() if k} for row in reader]
def get(row,key):
    if key in row:return row[key] or ''
    return next((v or '' for k,v in row.items() if key in k),'')
def num(v): return float(v.strip().replace(',','.'))
def tidy(v): return v.title() if v.isupper() else v
_,registry=read('anagrafica_impianti_attivi.csv')
date,prices=read('prezzo_alle_8.csv')
stations={}
for row in registry:
    try: lat,lon=num(get(row,'latitudine')),num(get(row,'longitudine'))
    except ValueError: continue
    if not (35<=lat<=48 and 6<=lon<=19):continue
    brand=tidy(get(row,'bandiera').strip())
    name=tidy(get(row,'nome impianto').strip())
    title=(name or 'Distributore') if not brand or brand.lower().startswith('pompe bianche') else brand
    stations[get(row,'idimpianto').strip()]={'title':title,'address':', '.join(filter(None,[tidy(get(row,'indirizzo').strip()),tidy(get(row,'comune').strip())])),'lat':lat,'lng':lon,'p':[[None,None] for _ in range(4)]}
for row in prices:
    s=stations.get(get(row,'idimpianto').strip())
    f={'benzina':0,'gasolio':1,'gpl':2,'metano':3}.get(get(row,'desccarburante').strip().lower())
    if s is None or f is None:continue
    try: p=num(get(row,'prezzo'))
    except ValueError:continue
    if not .3<=p<=5:continue
    m=0 if get(row,'isself').strip().lower() in ('1','true') else 1
    old=s['p'][f][m]
    if old is None or p<old:s['p'][f][m]=p
out=[s for s in stations.values() if any(p is not None for pair in s['p'] for p in pair)]
if len(out)<1000:raise RuntimeError('Dataset incompleto: '+str(len(out)))
dest=pathlib.Path('web/data');dest.mkdir(parents=True,exist_ok=True)
(dest/'stations.json').write_text(json.dumps({'date':date or 'non indicata','stations':out},ensure_ascii=False,separators=(',',':')),encoding='utf-8')
print('Distributori:',len(out))
