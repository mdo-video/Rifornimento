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
def extract(content,fuel):
 wb=load_workbook(io.BytesIO(content),read_only=True,data_only=True)
 out=set()
 for ws in wb:
  columns=None
  for row in ws.iter_rows(values_only=True):
   cells=[norm(v) for v in row]
   if columns is None:
    cost=next((i for i,x in enumerate(cells) if 'costo' in x and ('chilometr' in x or 'km' in x)),None)
    model=next((i for i,x in enumerate(cells) if 'modello' in x or 'descrizione' in x),None)
    brand=next((i for i,x in enumerate(cells) if 'marca' in x or 'costruttore' in x),None)
    if cost is not None and model is not None: columns=(brand,model,cost)
    continue
   brand,model,cost=columns
   if max(model,cost)>=len(row) or not row[model]:continue
   name=' '.join(str(row[i]).strip() for i in [brand,model] if i is not None and i<len(row) and row[i] is not None)
   name=' '.join(name.split())
   try: rate=float(str(row[cost]).replace(',','.'))
   except (ValueError,TypeError):continue
   if not 0<rate<20:continue
   f=fuel
   if f<0:
    lower=norm(name)
    if 'metano' in lower or 'natural power' in lower or re.search(r'\bcng\b',lower):f=3
    elif 'gpl' in lower or 'lpg' in lower:f=2
    else:continue
   out.add((f,name,rate))
 wb.close();return out
def main():
 target=pathlib.Path(sys.argv[1])/'aci2026.tsv';target.parent.mkdir(parents=True,exist_ok=True)
 rows=set();complete=True
 for fuel,name in SOURCES:
  try:
   req=urllib.request.Request(BASE+name,headers={'User-Agent':'Rifornimento catalog build'})
   with urllib.request.urlopen(req,timeout=12) as res: data=res.read(5*1024*1024)
   result=extract(data,fuel)
   if not result:raise ValueError('no recognized rows')
   rows.update(result);print(name,len(result))
  except Exception as e:complete=False;print('ACI source unavailable:',name,str(e))
 if complete and len(rows)>1000:
  temp=target.with_suffix('.tmp')
  temp.write_text(''.join(f'{f}\t{name}\t{rate:.4f}\n' for f,name,rate in sorted(rows)),encoding='utf-8')
  temp.replace(target)
 elif not target.exists():
  print('ACI catalog unavailable; existing verified reference and manual entry remain available.')
if __name__=='__main__':main()
