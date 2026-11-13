"""Add coordinated secondary motion to every Asa action; preserve the v6 wave arm curves."""
from pathlib import Path
import importlib.util,json,math,shutil
P=Path(__file__).resolve().parents[3];R=P/'output/asa_secondary_v7';O=R/'export'
spec=importlib.util.spec_from_file_location('v6',P/'output/asa/tools/build-performance-v6.py');v6=importlib.util.module_from_spec(spec);spec.loader.exec_module(v6)
def read(p):return json.loads(p.read_text(encoding='utf-8-sig'))
def write(p,j):p.write_text(json.dumps(j,indent=2)+'\n',encoding='utf-8')
def sample(c,t):
 a=c['Segments'];t0,x=a[:2];i=2
 while i<len(a):
  n=7 if a[i]==1 else 3;end,y=a[i+n-2:i+n]
  if t<=end:
   if a[i]==2:return x if t<end else y
   if a[i]!=1:return x+(y-x)*(t-t0)/(end-t0)
   u=max(0,min(1,(t-t0)/(end-t0)));b,c=a[i+2],a[i+4]
   return (1-u)**3*x+3*(1-u)**2*u*b+3*(1-u)*u*u*c+u**3*y
  t0,x=end,y;i+=n
 return x
def make():
 s=read(O/'Asa.model3.json');manifest=[]
 for entries in s['FileReferences']['Motions'].values():
  for e in entries:
   f=e['File'];m=read(P/'output/asa_performance_v6/export'/f);d=m['Meta']['Duration'];cs={c['Id']:c for c in m['Curves']};blink='blink.motion' in f
   # Keep the accepted wave's shoulder/elbow/wrist/palm curves byte-equivalent.
   for id,g in [('ParamBodyAngleX',1.65),('ParamBodyAngleY',1.35),('ParamBodyAngleZ',1.5),('ParamWeightShift',1.2),('ParamAngleZ',1.45)]:
    c=cs[id];a=c['Segments'];ix=[1];i=2
    while i<len(a):ix+=([i+2,i+4,i+6] if a[i]==1 else [i+2]);i+=7 if a[i]==1 else 3
    for i in ix:a[i]*=g
   if max(abs(sample(cs['ParamAngleX'],d*k/20)) for k in range(21))<.1:
    cs['ParamAngleX']=v6.curve('ParamAngleX',[(0,0),(d*.3,-.7 if blink else -4),(d*.65,1 if blink else 3),(d,0)])
   if max(abs(sample(cs['ParamBreath'],d*k/20)) for k in range(21))<.1:
    cs['ParamBreath']=v6.curve('ParamBreath',[(0,0),(d*.3,.1 if blink else .65),(d*.7,.05 if blink else .3),(d,0)])
   for id,lag,amp in [('ParamHairFront',.12,.47),('ParamHairBack',.3,.68),('ParamRibbon',.22,.58),('ParamSkirt',.28,.52),('ParamFlower',.1,.22)]:
    knots=[];steps=max(6,math.ceil(d/.25))
    for k in range(steps+1):
     t=d*k/steps;env=math.sin(math.pi*t/d)**2
     phase=2*math.pi*(t-lag)/(3.5 if d>6 else max(1.5,d*.7))
     driver=sample(cs['ParamBodyAngleX'] if id=='ParamSkirt' else cs['ParamAngleZ'],max(0,t-lag))/10
     value=env*amp*(.07 if blink else 1)*(math.sin(phase)*.65-driver*.5)
     knots.append((round(t,7),round(value,7) if k not in (0,steps) else 0))
    cs[id]=v6.curve(id,knots)
   m['Curves']=list(cs.values());seg=pts=0
   for c in m['Curves']:
    a=c['Segments'];i=2;pts+=1
    while i<len(a):n=7 if a[i]==1 else 3;seg+=1;pts+=3 if n==7 else 1;i+=n
   m['Meta'].update(CurveCount=len(cs),TotalSegmentCount=seg,TotalPointCount=pts)
   write(O/f,m);manifest.append({'file':f,'duration':d,'secondaryChannels':['ParamHairFront','ParamHairBack','ParamRibbon','ParamSkirt','ParamFlower','ParamBreath'],'waveArmCurvesPreserved':True})
 physics=read(P/'output/asa_performance_v6/export/asa.physics3.json')
 for setting in physics['PhysicsSettings']:
  for output in setting['Output']:output['Weight']=20
 write(O/'asa.physics3.json',physics)
 # Runtime physics blends a small reactive component over authored follow-through.
 native=R/'export_native'
 if (native/'asa.moc3').exists():
  ns=read(native/'asa.model3.json');s['FileReferences']['Textures']=ns['FileReferences']['Textures']
  for file in native.rglob('*'):
   if file.is_file() and (file.suffix in ('.moc3','.png') or file.name.endswith('.cdi3.json')):
    dst=O/file.relative_to(native);dst.parent.mkdir(exist_ok=True,parents=True);shutil.copy2(file,dst)
 write(O/'Asa.model3.json',s);write(R/'qa/secondary_manifest.json',manifest)
 print('Updated',len(manifest),'Asa clips')
if __name__=='__main__':make()
