import sys, urllib.request, io, pathlib, re, unicodedata
from openpyxl import load_workbook
BASE='https://aci.gov.it/app/uploads/2025/12/'
SOURCES=[
 (0,'Autoveicoli-BZ-IN-2026.xlsx'),(0,'Autoveicoli-BZ-OUT-2026.xlsx'),
 (1,'Autoveicoli-GA-IN-2026.xlsx'),(1,'Autoveicoli-GA-OUT-2026.xlsx'),
 (2,'Autoveicoli-BZ-GPL-e-IBR-BZ-GPL-IN-2026.xlsx'),
 (-1,'Autoveicoli-BZ-GPL-METANO-OUT-2026.xlsx')]
def norm(v):
 return ''.join(c for c in unicodedata.normalize('NFD',str(v or '').lower()) if unicodedata.category(c)!='Mn')
def gas_category(text):
 text=norm(text)
 methane=bool(re.search(r'\b(?:metano|methane|cng|natural[\s-]+power|tgi|g[\s-]?tron(?:ic)?|g[\s-]?tec|met)\b',text))
 lpg=bool(re.search(r'\b(?:gpl|lpg|easy[\s-]?power|eco[\s-]?g)\b',text))
 return 3 if methane and not lpg else 2 if lpg and not methane else -1
def extract(content,fuel):
 wb=load_workbook(io.BytesIO(content),read_only=True,data_only=True)
 out=set()
 for ws in wb:
  columns=None
  sheet=norm(ws.title)
  section=gas_category(sheet)
  for row in ws.iter_rows(values_only=True):
   cells=[norm(v) for v in row]
   populated=[x.strip() for x in cells if x.strip()]
   if fuel<0 and len(populated)==1:
    heading=populated[0]
    if re.fullmatch(r'(?:autoveicoli\s+)?(?:(?:benzina|benz|bz)\s*[-+/ ]\s*)?(?:gpl|metano)(?:\s+esclusivo|\s+fuori produzione|\s+in produzione)?',heading):
     section=gas_category(heading)
     continue
   if columns is None:
    cost=next((i for i,x in enumerate(cells) if 'costo' in x and ('chilometr' in x or 'km' in x)),None)
    model=next((i for i,x in enumerate(cells) if x.strip() in ('modello','descrizione modello','descrizione veicolo')),None)
    if model is None: model=next((i for i,x in enumerate(cells) if ('modello' in x or 'descrizione' in x or 'veicolo' in x) and not re.search(r'\b(?:id|codice|cod)\b',x)),None)
    brand=next((i for i,x in enumerate(cells) if 'marca' in x or 'costruttore' in x),None)
    fuel_col=next((i for i,x in enumerate(cells) if 'alimentazione' in x or x.strip() in ('carburante','fuel')),None)
    if cost is not None and model is not None: columns=(brand,model,cost,fuel_col)
    continue
   brand,model,cost,fuel_col=columns
   if max(model,cost)>=len(row) or not row[model]:continue
   name=' '.join(str(row[i]).strip() for i in [brand,model] if i is not None and i<len(row) and row[i] is not None)
   name=' '.join(name.split())
   try: rate=float(str(row[cost]).replace(',','.'))
   except (ValueError,TypeError):continue
   if not 0<rate<20:continue
   f=fuel
   if f<0:
    lower=norm(name+' '+(str(row[fuel_col] or '') if fuel_col is not None and fuel_col<len(row) else ''))
    f=gas_category(lower)
    if f<0:
     # A known section also covers generic BI-FUEL labels without a gas suffix.
     # Mixed/contradictory explicit labels are never guessed.
     if re.search(r'\b(?:gpl|lpg)\b',lower) and re.search(r'\b(?:metano|met|cng)\b',lower):continue
     f=section
    if f<0:continue
   out.add((f,name,rate))
 wb.close();return out
def load_rows(path):
 rows=set()
 if not path.is_file():return rows
 for line in path.read_text(encoding='utf-8').splitlines():
  try:
   f,name,rate=line.split('\t');f=int(f);rate=float(rate)
   if f in range(4) and name and 0<rate<20:rows.add((f,name,rate))
  except (ValueError,TypeError):continue
 return rows
def write_rows(target,rows):
 temp=target.with_suffix('.tmp')
 temp.write_text(''.join(f'{f}\t{name}\t{rate:.4f}\n' for f,name,rate in sorted(rows)),encoding='utf-8')
 temp.replace(target)
def main():
 target=pathlib.Path(sys.argv[1])/'aci2026.tsv';target.parent.mkdir(parents=True,exist_ok=True)
 rows=set();report=[]
 for fuel,name in SOURCES:
  cache=target.parent/(name+'.tsv')
  try:
   req=urllib.request.Request(BASE+name,headers={'User-Agent':'Rifornimento catalog build'})
   with urllib.request.urlopen(req,timeout=12) as res: data=res.read(5*1024*1024)
   result=extract(data,fuel)
   if not result:raise ValueError('no recognized rows')
   write_rows(cache,result);status='importato'
  except Exception as e:
   result=load_rows(cache);status='cache' if result else 'non disponibile'
   print('ACI source unavailable:',name,str(e))
  rows.update(result);report.append(f'{name}: {len(result)} ({status})')
  print(report[-1])
 verified=(2,'LANCIA YPSILON 1.2 69CV 5P BENZ+GPL',.4133)
 if not any(f==2 and norm(name)==norm(verified[1]) for f,name,rate in rows):
  rows.add(verified);report.append('G.U. 297/2025 S.O. 40, p. 66: 1 riferimento verificato (ID 23566)')
 verified_qubo=(3,'FIAT QUBO 1.4 70CV BENZ+MET',.4032)
 if not any(f==3 and norm(name)==norm(verified_qubo[1]) for f,name,rate in rows):
  rows.add(verified_qubo);report.append('G.U. 297/2025 S.O. 40, p. 67: 1 riferimento verificato (ID 23513)')
 if rows:
  write_rows(target,rows)
  counts={f:sum(1 for row in rows if row[0]==f) for f in range(4)}
  coverage=target.parent/'aci2026-coverage.txt'
  coverage.write_text('ACI 2026 — archivio convenzionale, copertura non necessariamente completa.\n'+
   'Benzina: %d | Gasolio: %d | GPL: %d | Metano: %d\n'%tuple(counts.values())+
   '\n'.join(report)+'\n',encoding='utf-8')
  print('ACI catalog:',len(rows),'rows',counts)
 else:
  print('ACI catalog unavailable; existing reference and manual entry remain available.')
if __name__=='__main__':main()
