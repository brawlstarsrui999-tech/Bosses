from zipfile import ZipFile
from PIL import Image
import sys,json,io,hashlib
from pathlib import Path
old,new=sys.argv[1:3]
ns='assets/twixdeep/'
with ZipFile(old) as a,ZipFile(new) as b:
 assert not b.testzip() and len(set(b.namelist()))==len(b.namelist())
 for n in a.namelist():
  if not n.startswith(ns):assert a.read(n)==b.read(n),n
 print('old entries:',len(a.namelist()))
 for n in b.namelist():
  if not n.startswith(ns):continue
  if n.endswith('.json'):obj=json.loads(b.read(n))
  if '/items/' in n:
   name=obj['model']['model'].split(':')[1]
   mesh=json.loads(b.read(ns+'models/'+name+'.json'))
   for e in mesh['elements']:
    assert all(-16<=x<y<=32 for x,y in zip(e['from'],e['to']))
    assert e.get('rotation',{}).get('angle',0) in (-45,-22.5,0,22.5,45)
    assert len(e['faces'])==6 and all(0<=v<=16 for f in e['faces'].values() for v in f['uv'])
 assert Image.open(io.BytesIO(b.read(ns+'textures/item/crypt.png'))).size==(256,256)
 for data in json.loads(b.read(ns+'sounds.json')).values():
  for s in data['sounds']:assert b.read(ns+'sounds/'+s.split(':')[1]+'.ogg').startswith(b'OggS')
 print('new entries:',sum(n.startswith(ns) for n in b.namelist()))
 assert Path(new+'.sha1').read_text().split()[0]==hashlib.sha1(Path(new).read_bytes()).hexdigest()
