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
wb=Workbook();ws=wb.active;ws.title='GPL e metano'
ws.append(['Marca','Modello','Alimentazione','Costo chilometrico']);ws.append(['FIAT','PANDA','METANO',.42]);ws.append(['FIAT','PUNTO','GPL',.35])
buf=io.BytesIO();wb.save(buf)
assert extract(buf.getvalue(),-1)=={(3,'FIAT PANDA',.42),(2,'FIAT PUNTO',.35)}
print('ACI parser tests OK (synthetic workbook)')

wb=Workbook();ws=wb.active;ws.title='GPL e metano'
ws.append(['ID Modello','Marca','Modello','COSTO KM\n15.000 KM','Fringe benefit annuale']);ws.append([23566,'LANCIA','YPSILON 1.2 69CV 5P BENZ+GPL',.4133,1549.88]);ws.append([123,'FIAT','PANDA 0.9 METANO',.42,1000]);ws.append([456,'FIAT','PANDA ignoto',.4,1000]);buf=io.BytesIO();wb.save(buf)
assert extract(buf.getvalue(),-1)=={(2,'LANCIA YPSILON 1.2 69CV 5P BENZ+GPL',.4133),(3,'FIAT PANDA 0.9 METANO',.42)}
assert extract(buf.getvalue(),2)=={(2,'LANCIA YPSILON 1.2 69CV 5P BENZ+GPL',.4133),(2,'FIAT PANDA 0.9 METANO',.42),(2,'FIAT PANDA ignoto',.4)}

wb=Workbook();ws=wb.active;ws.title='GPL e metano'
ws.append(['BENZINA-METANO'])
ws.append(['ID Modello','Marca','Modello','Costo km 15.000 km'])
ws.append([23513,'FIAT','QUBO 1.4 70CV BENZ+MET',.4032])
ws.append([1,'SEAT','MII 1.0 68CV MET',.2965])
ws.append([2,'TEST','MODEL BI-FUEL',.4])
ws.append(['BENZINA-GPL'])
ws.append(['ID Modello','Marca','Modello','Costo km 15.000 km'])
ws.append([3,'TEST','CAR BI-FUEL',.5])
buf=io.BytesIO();wb.save(buf)
assert extract(buf.getvalue(),-1)=={(3,'FIAT QUBO 1.4 70CV BENZ+MET',.4032),(3,'SEAT MII 1.0 68CV MET',.2965),(3,'TEST MODEL BI-FUEL',.4),(2,'TEST CAR BI-FUEL',.5)}
