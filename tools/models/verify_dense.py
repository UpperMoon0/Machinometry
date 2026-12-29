import io,json,sys,zipfile
from PIL import Image
from pathlib import Path
from functools import lru_cache
from dense import AXES,rect,span,cells

with zipfile.ZipFile(sys.argv[1]) as z:
    entries=set(z.namelist())
    total=states=pixels=images=0
    old=new=0
    for d in map(Path,sys.argv[2:]):
        a,=(d/'shared').glob('**/assets/machinometry*/blockstates')
        a=a.parent
        @lru_cache(None)
        def tex(id):
            relative=id.split(':')[1]+'.png'
            path='assets/'+a.name+'/textures/'+relative
            f=io.BytesIO(z.read(path)) if path in entries else a/'textures'/relative
            with Image.open(f) as im:
                assert im.size==(16,16)
                return im.convert('RGBA')
        def lookup(model, overrides):
            textures=model['textures']|overrides
            out={}
            for e in model['elements']:
                for side,face in e['faces'].items():
                    depth=span(e,AXES[side][2])[1]
                    tile=tex(textures[face['texture'][1:]])
                    x0,y0,x1,y1=rect(e,side)
                    u0,v0,u1,v1=face['uv']
                    assert x1-x0==u1-u0 and y1-y0==v1-v0
                    for x,y in cells((x0,y0,x1,y1)):
                        key=side,depth,x,y
                        assert key not in out
                        out[key]=tile.getpixel((u0+x-x0,v0+y-y0))
            return out
        for f in sorted((a/'blockstates').glob('*.json')):
            if a.name=='machinometry' and f.stem.endswith('flow_meter'):continue
            total+=1
            path='assets/'+a.name+'/models/block/'
            source=a/'models/block'
            regular=json.loads((source/f.name).read_text())
            reduced=json.loads(z.read(path+f.name))
            prev=sum(len(e['faces']) for e in regular['elements'])
            current=sum(len(e['faces']) for e in reduced['elements'])
            assert current<=prev
            old+=prev
            new+=current
            if f.stem in ('cell_occupancy','storage_bytes','chemical_tank','precision_tachometer','node_activity'):
                print(f.stem,prev,current)
            for powered in [False,True]:
                orig_lit=new_lit={}
                if powered:
                    filename=f.stem+'_alarm.json'
                    if not (source/filename).exists():continue
                    orig_lit=json.loads((source/filename).read_text())['textures']
                    new_lit=json.loads(z.read(path+filename))['textures']
                expected=lookup(regular,orig_lit)
                assert lookup(reduced,new_lit)==expected,f
                states+=1
                pixels+=len(expected)
        images+=tex.cache_info().currsize
    print(f'{total} models, {states} states, {pixels} face texels verified in {images} textures. {old} -> {new} quads.')
