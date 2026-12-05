import json,re,pathlib,urllib.request,concurrent.futures,sys
COMMIT="ad1d97654d7ac50b393bfeafad3b8b21f5f15657"
ROOT="https://raw.githubusercontent.com/gor3a/vehicle-makes-models/"+COMMIT+"/"
def fetch(url):
    with urllib.request.urlopen(urllib.request.Request(url,headers={"User-Agent":"Rifornimento-catalog-build"}),timeout=90) as r:
        return r.read()
def one(path):
    doc=json.loads(fetch(ROOT+path))
    result=[]
    if not isinstance(doc,dict): return result
    for make in doc.get("makes",[]):
        if not isinstance(make,dict): continue
        for model in make.get("models",[]):
            for gen in model.get("generations",[]):
                for engine in gen.get("engines",[]):
                    fuel={"gasoline":0,"diesel":1}.get(str(engine.get("fuelType","")).lower())
                    if fuel is None: continue
                    label=engine.get("label","")
                    if re.search(r"\b(?:LPG|CNG|hybrid|flex|ethanol|methane)\b",label,re.I): continue
                    cc=engine.get("displacementCc"); hp=engine.get("powerHp")
                    start=gen.get("yearStart"); end=gen.get("yearEnd")
                    if not all(isinstance(n,int) and n>0 for n in (cc,hp,start,end)) or end<start: continue
                    value=str((engine.get("specs") or {}).get("ENGINE SPECS / Fuel capacity",""))
                    matches=re.findall(r"(?<![\d.,])(\d+(?:[.,]\d+)?)\s*(?:L|liters|litres)\b",value,re.I)
                    if len(matches)!=1: continue
                    cap=float(matches[0].replace(",","."))
                    if not 10<=cap<=250: continue
                    name=make["name"]+" "+model["name"]+" "+label
                    if any(c in name for c in "\t\r\n"): continue
                    result.append((name,start,end,cc,hp,fuel,cap))
    return result
tree=json.loads(fetch("https://api.github.com/repos/gor3a/vehicle-makes-models/git/trees/"+COMMIT+"?recursive=1"))
paths=[x["path"] for x in tree["tree"] if re.fullmatch(r"data/json/[^/]+\.json",x["path"]) and x.get("type")=="blob"]
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
    result=sorted(set(row for group in pool.map(one,paths) for row in group))
if len(result)<1000: raise RuntimeError("Tank dataset incomplete: "+str(len(result)))
panda=[x for x in result if x[0]=="Fiat Panda 0.9L Turbo TwinAir 5MT FWD (85 HP)" and x[1]<=2014<=x[2] and x[3:6]==(875,86,0)]
if not any(abs(x[6]-37.1)<.01 for x in panda): raise RuntimeError("Panda regression")
dest=pathlib.Path(sys.argv[1]);dest.mkdir(parents=True,exist_ok=True)
(dest/"tanks.tsv").write_text("".join("\t".join(map(str,row))+"\n" for row in result),encoding="utf-8")
(dest/"tanks-license.txt").write_text("Tank index derived from vehicle-makes-models (gor3a), upstream autoevolution.com; ODbL 1.0.\nhttps://github.com/gor3a/vehicle-makes-models/tree/"+COMMIT+"\nhttps://opendatacommons.org/licenses/odbl/1-0/\nChanges: extracted explicit litre capacities for conventional gasoline/diesel variants, filtered invalid values, flattened fields.\n\n"+fetch(ROOT+"LICENSE-DATA").decode("utf-8"),encoding="utf-8")
print("Tank rows:",len(result),"Panda:",panda)
