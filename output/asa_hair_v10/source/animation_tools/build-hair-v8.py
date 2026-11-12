from pathlib import Path
import importlib.util,json,math,shutil
P=Path(__file__).resolve().parents[3];R=P/'output/asa_hair_v8';O=R/'export'
spec=importlib.util.spec_from_file_location('v7',P/'output/asa/tools/build-secondary-v7.py');v7=importlib.util.module_from_spec(spec);spec.loader.exec_module(v7)
read=v7.read;write=v7.write;curve=v7.v6.curve
def make():
 s=read(O/'Asa.model3.json');report=[]
 for group,entries in s['FileReferences']['Motions'].items():
  for e in entries:
   f=e['File'];m=read(P/'output/asa_secondary_v7/export'/f);d=m['Meta']['Duration'];cs={c['Id']:c for c in m['Curves']}
   if group in ('LookLeft','LookRight'):
    sign=-1 if group=='LookLeft' else 1;d=4.5
    # One intention; eyes lead, head follows, torso follows a little later.
    keys={'ParamEyeBallX':[(0,0),(.15,0),(.4,.42*sign),(2.55,.42*sign),(3.25,0),(d,0)],
     'ParamAngleX':[(0,0),(.3,0),(.95,10*sign),(2.5,10*sign),(3.65,0),(d,0)],
     'ParamBodyAngleX':[(0,0),(.46,0),(1.12,2.6*sign),(2.65,2.6*sign),(3.85,0),(d,0)],
     'ParamWeightShift':[(0,0),(.6,0),(1.3,.2*sign),(2.7,.2*sign),(4,0),(d,0)],
     'ParamAngleZ':[(0,0),(.5,0),(1.15,-.7*sign),(2.5,-.7*sign),(3.8,0),(d,0)],
     'ParamBodyAngleZ':[(0,0),(.65,0),(1.35,-.3*sign),(2.7,-.3*sign),(4,0),(d,0)]}
    # Stretch remaining channels with the longer turn instead of cutting them off.
    for c in cs.values():
     a=c['Segments'];i=2
     while i<len(a):
      for j in ([1,3,5] if a[i]==1 else [1]):a[i+j]*=d/3.5
      i+=7 if a[i]==1 else 3
    for id,knots in keys.items():cs[id]=curve(id,knots)
   blink=group=='Blink'
   for id,lag,amp,phase in [('ParamHairFront',.10,.72,0),('ParamHairBack',.28,.9,.7),('ParamHairSide',.2,.75,1.3),('ParamHairTip',.38,.8,2.1)]:
    steps=max(8,math.ceil(d/.14));knots=[]
    for k in range(steps+1):
     t=d*k/steps;env=math.sin(math.pi*t/d)**2;u=max(0,t-lag)
     yaw=v7.sample(cs['ParamAngleX'],u)/15
     velocity=(v7.sample(cs['ParamAngleX'],min(d,u+.08))-v7.sample(cs['ParamAngleX'],max(0,u-.08)))/10
     slow=.6*math.sin(2*math.pi*u/3.2+phase)
     flutter=.22*math.sin(2*math.pi*u/1.4+phase*1.7)
     value=math.tanh(slow+flutter-yaw*.5-velocity*.35)*amp*env*(.025 if blink else 1)
     knots.append((round(t,7),round(value,7) if 0<k<steps else 0))
    cs[id]=curve(id,knots)
   m['Curves']=list(cs.values());seg=pts=0
   for c in m['Curves']:
    a=c['Segments'];i=2;pts+=1
    while i<len(a):n=7 if a[i]==1 else 3;seg+=1;pts+=3 if n==7 else 1;i+=n
   m['Meta'].update(Duration=d,CurveCount=len(cs),TotalSegmentCount=seg,TotalPointCount=pts)
   write(O/f,m);report.append({'file':f,'duration':d,'hairChannels':['ParamHairFront','ParamHairBack','ParamHairSide','ParamHairTip']})
 native=R/'export_native'
 if (native/'asa.moc3').exists():
  ns=read(native/'asa.model3.json');s['FileReferences']['Textures']=ns['FileReferences']['Textures']
  for file in native.rglob('*'):
   if file.is_file() and (file.suffix in ('.moc3','.png') or file.name.endswith('.cdi3.json')):
    dst=O/file.relative_to(native);dst.parent.mkdir(exist_ok=True,parents=True);shutil.copy2(file,dst)
 write(O/'Asa.model3.json',s);write(R/'qa/hair_manifest.json',report)
 print('Updated all 11 clips; look turns 4.5s, four independent hair channels')
if __name__=='__main__':make()
