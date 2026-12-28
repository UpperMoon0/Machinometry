"""Build an optional, client-only resource pack for walls of instruments."""
import argparse
import json
from pathlib import Path
import subprocess
import tempfile
import zipfile
from itertools import product
from collections import defaultdict

# Signed, one-based model axes for vanilla face U, V and depth toward viewer.
AXES = dict(north=(-1,-2,-3), south=(1,-2,3), west=(3,-2,-1),
            east=(-3,-2,1), up=(1,3,2), down=(1,-3,-2))


def span(box, axis):
    i = abs(axis)-1
    a,b = box['from'][i], box['to'][i]
    return (a,b) if axis > 0 else (16-b,16-a)


def rect(box, side):
    u,v,_ = AXES[side]
    x,r = span(box,u)
    y,b = span(box,v)
    return x,y,r,b


def cells(bounds):
    x,y,r,b = bounds
    return product(range(x,r),range(y,b))


def planes(elements):
    """Group only coplanar, identically oriented faces, retaining exact source UVs."""
    groups = defaultdict(list)
    for e in elements:
        assert 'rotation' not in e
        for side,face in e['faces'].items():
            x,y,r,b = rect(e,side)
            u,v,s,t = face['uv']
            assert (s-u,t-v) == (r-x,b-y) and set(face) == {'texture','uv'}
            assert 0 <= x < r <= 16 and 0 <= y < b <= 16
            depth = span(e,AXES[side][2])[1]
            groups[side,depth].append(((x,y,r,b),face['texture'][1:],u-x,v-y))
    return groups


def partition(remaining, vertical):
    """Greedy row-first or column-first sweep. Never fill holes or concave outlines."""
    if vertical:
        remaining = {(v,u) for u,v in remaining}
    while remaining:
        x,y = min(remaining,key=lambda p:(p[1],p[0]))
        r,b = x+1,y+1
        while (r,y) in remaining:
            r += 1
        while all((i,b) in remaining for i in range(x,r)):
            b += 1
        remaining.difference_update(cells((x,y,r,b)))
        yield (y,x,b,r) if vertical else (x,y,r,b)


def surface(side,depth,bounds,texture,uv):
    # A one-texel backing box with only its authored exterior face enabled.
    x,y,r,b = bounds
    start,end = [0]*3,[0]*3
    for axis,a,z in zip(AXES[side],(x,y,depth-1),(r,b,depth)):
        i = abs(axis)-1
        start[i],end[i] = (a,z) if axis>0 else (16-z,16-a)
    return {'from':start,'to':end,'faces':{side:dict(texture='#'+texture,uv=uv)}}


def compile_pack(repo, root, jobs):
    assets, = (repo/'shared').glob('**/assets/machinometry*/blockstates')
    assets = assets.parent
    ns = assets.name
    models = root/'assets'/ns/'models/block'
    tiles = root/'assets'/ns/'textures/block/dense'
    for d in (models,tiles):
        d.mkdir(parents=True, exist_ok=True)
    old = new = 0
    for f in sorted((assets/'blockstates').glob('*.json')):
        if ns == 'machinometry' and f.stem.endswith('_flow_meter'):
            continue
        src = assets/'models/block'
        model = json.loads((src/f.name).read_text())
        alert = src/(f.stem+'_alarm.json')
        overrides = json.loads(alert.read_text())['textures'] if alert.exists() else {}
        materials = model['textures'].copy()
        powered = overrides.copy()
        source = planes(model['elements'])
        old += sum(map(len,source.values()))
        merged = []
        pixels = {}
        for (side,depth),faces in source.items():
            sheet = side+str(depth)
            tile = {}
            for bounds,key,du,dv in faces:
                for x,y in cells(bounds):
                    assert (x,y) not in tile, (f,side,depth)
                    tile[x,y] = (key,x+du,y+dv)
            pixels[side,depth] = tile
            rectangles = [part[0] for part in faces]
            if len(rectangles)>1:
                rectangles = min(rectangles, list(partition(set(tile),False)),
                                 list(partition(set(tile),True)), key=len)
            bake = False
            for bounds in rectangles:
                offsets = {(key,u-x,v-y) for x,y in cells(bounds) for key,u,v in [tile[x,y]]}
                if len(offsets)==1:
                    key,du,dv = offsets.pop()
                    x,y,r,b = bounds
                    merged.append(surface(side,depth,bounds,key,[x+du,y+dv,r+du,b+dv]))
                else:
                    bake = True
                    merged.append(surface(side,depth,bounds,sheet,bounds))
            if not bake:
                continue
            for suffix,table in [('',materials),('_lit',powered)]:
                if suffix and not any(key in overrides for _,key,_,_ in faces):
                    continue
                name = f.stem+'_'+sheet+suffix
                table[sheet] = ns+':block/dense/'+name
                palette = model['textures'] | (overrides if suffix else {})
                def texture(key):
                    return assets/'textures'/(palette[key].split(':')[1]+'.png')
                jobs.extend([str(tiles/(name+'.png')),f"{texture('particle')}\t0 0 0 0 16 16"])
                for (x,y,r,b),key,du,dv in faces:
                    jobs.append(f"{texture(key)}\t{x+du} {y+dv} {x} {y} {r-x} {b-y}")
                jobs.append('')

        # Reproject every output quad. Preserve face position, normal, coverage,
        # material and source texel, including the material overridden on alarm.
        output = planes(merged)
        assert output.keys() == source.keys()
        for (side,depth),faces in output.items():
            sheet = side+str(depth)
            original = pixels[side,depth]
            remaining = original.copy()
            for bounds,key,du,dv in faces:
                for x,y in cells(bounds):
                    expected = remaining.pop((x,y))
                    actual = original[x+du,y+dv] if key == sheet else (key,x+du,y+dv)
                    assert expected == actual
                    if expected[0] in overrides:
                        assert key in powered
            assert not remaining
        new += len(merged)
        model.update(textures=materials,elements=merged)
        (models/f.name).write_text(json.dumps(model,separators=(',',':')))
        if overrides:
            (models/alert.name).write_text(json.dumps(dict(parent=ns+':block/'+f.stem,textures=powered)))
    print(ns,old,'->',new,'quads', flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    parser.add_argument('repositories',nargs='+',type=Path)
    formats = {'1.12.2':3, '1.16.5':6, '1.20.1':15, '1.21.1':34, '26.1.2':84, '26.2':88}
    parser.add_argument('--minecraft',choices=formats,default='1.21.1')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        jobs = []
        for repo in args.repositories:
            compile_pack(repo,root,jobs)
        subprocess.run(['java',str(Path(__file__).with_name('PackFaces.java'))],
                       input='\n'.join(jobs)+'\n',text=True,check=True)
        version = formats[args.minecraft]
        meta = dict(pack_format=version, description='Machinometry • Dense factories')
        if version >= 65:
            meta.update(min_format=[version,0], max_format=[version,0])
        (root/'pack.mcmeta').write_text(json.dumps(dict(pack=meta)))
        with zipfile.ZipFile(args.output,'w',compression=zipfile.ZIP_DEFLATED) as pack:
            for path in sorted(root.rglob('*')):
                if path.is_file():
                    entry = zipfile.ZipInfo(path.relative_to(root).as_posix())
                    pack.writestr(entry,path.read_bytes(),compress_type=zipfile.ZIP_DEFLATED)
