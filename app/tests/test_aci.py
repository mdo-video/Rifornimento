import io, pathlib, sys, tempfile
from openpyxl import Workbook
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/'tools'))
from build_aci import extract,write_rows,load_rows
wb=Workbook();ws=wb.active;ws.title='GPL e metano'
ws.append(['Marca','Modello','Costo chilometrico']);ws.append(['FIAT','PANDA GPL',.354]);ws.append(['FIAT','PANDA METANO',.42]);ws.append(['FIAT','PANDA ignoto',.4])
buf=io.BytesIO();wb.save(buf)
assert extract(buf.getvalue(),-1)=={(2,'FIAT PANDA GPL',.354),(3,'FIAT PANDA METANO',.42)}
assert len(extract(buf.getvalue(),0))==3
with tempfile.TemporaryDirectory() as d:
 p=pathlib.Path(d)/'rows.tsv'
 write_rows(p,{(0,'FIAT PANDA',.354)})
 assert load_rows(p)=={(0,'FIAT PANDA',.354)}
print('ACI parser tests OK (synthetic workbook)')
