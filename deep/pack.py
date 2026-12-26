"""python pack.py existing.zip updated.zip"""
from PIL import Image,ImageDraw
import random,math,json,zipfile,sys,hashlib
from pathlib import Path
random.seed(33)
root=Path('assets')
def write(path,data):
 p=root/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(data,separators=(',',':')))
write('sounds.json',{s:{'sounds':['twixdeep:'+s]} for s in ['rise','roar','breath']})
# 4x4 atlas, 64px per surface
pal=['091524 142a42 265366','040919 0d1629 1c263d','083045 107576 50d9c9','20142c 524861 b9a886','90816c d4c594 fff6cc','260e33 631955 b53685','451585 a832ea ffd3ff','0c5358 23d6be b6ffda','13132a 152940 438b99','030412 090614 280d24','260622 490d31 933554','120c29 291748 7530a0','473629 825941 c69968','1a2836 294556 699d98','20374b 33586e 99c8ca','050716 121c34 204561']
img=Image.new('RGB',(256,256))
for i,P in enumerate(pal):
 a,b,c=[[int(t[j:j+2],16) for j in (0,2,4)] for t in P.split()]
 tile=Image.new('RGB',(64,64));D=ImageDraw.Draw(tile)
 for y in range(64):
  for x in range(64):
   edge=min(x,y,63-y,63-x)
   h=.67+.16*math.sin(x*.35+math.sin(y*.31))+.11*math.sin((y+x)*.45)+random.uniform(-.13,.13)
   if i in (4,3):h+=.38*math.cos(x*.13)
   if i in (6,7):h=2.2-math.hypot(x-32,y-32)/23+random.random()*.35
   if edge<3:h=1.62-.22*edge if min(x,y)==edge else .22
   if edge in (4,5):h*=.55
   tile.putpixel((x,y),tuple(round(m+(l-m)*max(0,1-h)+(n-m)*min(1,max(0,h-1))) for l,m,n in zip(a,b,c)))
 if i in (0,2,8,15,11):
  for j in range(15):
   x,y=random.randrange(6,58),random.randrange(6,58)
   for k in range(random.randrange(3,14)):
    D.rectangle((x,y,x+1,y+1),fill=tuple(a if j%3 else c));x+=random.choice([-1,0,1]);y+=1
  for j in range(42):
   x,y=random.randrange(5,58),random.randrange(5,58)
   D.rectangle((x,y,x+j%3,y+j%2),fill=random.choice(['#317785','#5fdcca','#0c434c'] if i!=11 else ['#ca51ff','#7534b9']))
 img.paste(tile,(64*(i%4),64*(i//4)))
(root/'textures/item').mkdir(parents=True,exist_ok=True);img.save(root/'textures/item/crypt.png')
parts={}
def start(name):
 global E
 E=parts[name]=[]
def box(x,y,z,w,h,l,t=0,axis='x',ang=0):
 xyz=[round(8+8*f,4) for f in (x,y,z)]
 u,v=t%4*4,t//4*4
 e={'from':[round(q-4*r,4) for q,r in zip(xyz,(w,h,l))],'to':[round(q+4*r,4) for q,r in zip(xyz,(w,h,l))],'faces':{k:{'uv':[u,v,u+4,v+4],'texture':'#0'} for k in 'south north east west up down'.split()}}
 if ang:e['rotation']=dict(axis=axis,angle=ang,origin=xyz)
 if t in [6,7]:e['light_emission']=15
 assert min(e['from'])>=-16 and max(e['to'])<=32,e
 E.append(e)
def spike(x,y,z,r,h,t=3,s=1,axis='x',angle=0):
 for j,(f,k) in enumerate([(0.22,1),(.57,.68),(.86,.32)]):
  off=h*f*s
  box(x-off*math.sin(math.radians(angle))*(axis=='z'),y+off*math.cos(math.radians(angle)),z+off*math.sin(math.radians(angle))*(axis=='x'),r*k,h*[.44,.32,.28][j],r*k,t if j<2 else {3:4,2:7,11:6}.get(t,t),axis,angle)
for rage in [0,1]:
 start('thorax'+str(rage))
 box(0,0,0,2.3,1.84,4.6,1)
 for j in range(5):
  z=1.68-j*.86
  box(0,.65,z,2.48-j*.09,.88,1,11 if rage else 8,'x',-22.5)
  for s in (-1,1):
   box(1.14*s,.03,z,.53,1.53,.72,0,'z',-s*22.5)
   box(1.37*s,.18,z,.15,.97,.17,6 if rage else 2,'z',-s*22.5)
   spike(1.06*s,.71,z,.29,.8+.41*math.sin(j),2,1,'z',-s*22.5)
   if rage:box(s*.67,1.12,z,.105,.09,1,6,'x',-22.5)
  spike(0,1,z,.43,[.52,1.24,1.63,1.29,.83][j],11 if rage else 0,1,'x',-22.5)
 start('hood'+str(rage))
 # Frontal chelicerae edged with ivory barbs
 for s in (-1,1):
  for i in range(3):
   box(s*(.84+.14*i),.34-.23*i,.94-.29*i,.26,.29,.92,13,'x',22.5)
   spike(s*(.84+.14*i),.42-.23*i,.88-.29*i,.17,.6,3,1,'x',-45)
 box(0,.14,.58,1.91,.72,1.9,0)
 box(0,-.21,1.02,1.74,.43,1.46,9)
 for s in (-1,1):
  box(s*.88,.03,.84,.52,1.05,1.64,8,'z',-22.5*s)
  box(s*.53,.48,.85,.83,.43,1.66,11 if rage else 15,'z',s*22.5)
  for j in range(3):
   box(s*(.35+.28*j),.18+j*.1,1.68-j*.025,.26,.09+j*.03,.19,6 if rage else 7,'z',22.5*s)
   spike(s*(.99+j*.05),.33,.1+j*.4,.24,1.09-j*.18,2,1,'z',-s*45)
  for j in range(4):
   spike(s*(.12+j*.23),-.19,1.8-j*.045,.18,[.54,.36,.46,.87][j],3,-1,'z',-s*22.5)
  box(s*1.03,-.3,1.43,.29,.92,.37,3,'x',-22.5)
  spike(s*1.03,-.69,1.6,.24,.72,3,-1,'z',-s*45)
 box(0,.41,1.65,.44,.45,.27,1,'z',45)
 box(0,.41,1.8,.24,.24,.08,6,'z',45)
start('jaw')
box(0,-.26,.92,1.66,.42,1.85,0)
box(0,-.06,.95,1.43,.21,1.55,10)
for i in range(-4,5):spike(i*.18,0,1.72-abs(i)*.04,.125,.22+.25*(i%2),3)
for s in [-1,1]:
 for i in range(4):spike(s*.73,0,.4+i*.29,.14,.32,3)
 spike(.55*s,-.37,1.41,.21,.56,2,-1,'x',22.5)
start('heart')
for n,t in enumerate([11,6,7]):
 box(0,.07,n*.13,1.03-n*.31,1.03-n*.31,.74,t,'z',45)
start('rib')
for j in range(3):
 box(.27*j,.02,.17*j,.21,1.2-j*.24,.28,13,'z',-22.5)
 spike(.27*j,.54-.12*j,.17*j,.18,.31,3,1,'z',-22.5)
start('tail')
for j in range(4):
 z=-.3-j*.54;r=1.85-j*.34
 box(0,-.08*j,z,r,r*.74,.68,[0,8,0,2][j])
 spike(0,r*.33-.08*j,z,.28,.9-j*.13,2,1,'x',-45)
 for s in (-1,1):box(s*r*.48,-.08*j,z,.15,.51,.17,7)
# Limb meshes run from 0 to -2 on Y. Joint transforms aim and stretch them.
for name,w in [('femur',.68),('tibia',.51)]:
 start(name)
 box(0,-.98,0,w*.71,2,w*.71,1)
 for s in [-1,1]:
  box(s*w*.36,-.57,0,.14,.98,w*.87,13,'z',s*22.5)
  spike(s*w*.46,-.51,0,.195,.81,2,1,'z',-s*22.5)
  box(s*w*.26,-1.42,w*.29,.095,.71,.09,3)
 if name=='tibia':
  spike(0,-1.18,.16,.24,.79,3,-1,'x',-45)
 for j in range(4):
  r=w*(1.1-j*.14)
  box(0,-.22-j*.47,0,r,.46,r,8 if j%2==0 else 0)
  box(0,-.44-j*.47,0,r*.91,.07,r*.91,2)
  box(0,-.21-j*.47,r*.5,.09,.34,.06,7 if j==0 else 2)
  if j<3:spike(0,-.23-j*.48,-r*.37,.15,.58-j*.09,3,1,'x',-45)
 box(0,-.02,0,w*1.18,w*1.18,w*1.18,15,'x',45)
 box(0,-.02,w*.71,w*.46,w*.46,.13,6,'z',45)
start('foot')
box(0,0,0,.59,.57,.67,8)
for j in [-1,0,1]:
 box(.24*j,-.08,.34,.212,.25,.74,3,'x',22.5)
 box(.24*j,-.287,.78,.155,.16,.38,4,'x',45)
 box(.24*j,.054,.27,.125,.087,.38,14,'x',22.5)
start('spike')
spike(0,0,0,.59,2.69,11)
for s in [-1,1]:spike(s*.22,0,0,.34,1.62,2,1,'z',-22.5*s)
for name,e in parts.items():
 write('items/'+name+'.json',{'model':{'type':'minecraft:model','model':'twixdeep:item/'+name}})
 write('models/item/'+name+'.json',{'textures':{'0':'twixdeep:item/crypt'},'elements':e})
print({k:len(v) for k,v in parts.items()})
src,out=sys.argv[1:]
assert src!=out
with zipfile.ZipFile(src) as a,zipfile.ZipFile(out,'w',8) as b:
 for n in a.namelist():
  if not n.startswith('assets/twixdeep/'):b.writestr(n,a.read(n))
 for p in sorted(root.rglob('*')):
  if p.is_file():b.write(p,'assets/twixdeep/'+str(p.relative_to(root)))
Path(out+'.sha1').write_text(hashlib.sha1(Path(out).read_bytes()).hexdigest()+'  TwixRPG-Full.zip\n')
