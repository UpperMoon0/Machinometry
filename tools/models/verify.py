"""Check each resolved state including inherited alarm materials."""
from pathlib import Path
import sys
import json
from itertools import combinations
from functools import cache
from struct import unpack

AXES = dict(north=(0,1),south=(0,1),west=(2,1),east=(2,1),up=(0,2),down=(0,2))


def verify(repo):
    art = next((repo/'shared').glob('**/assets/machinometry*/blockstates')).parent
    @cache
    def load(ref):
        namespace, path = ref.split(':')
        assert namespace == art.name
        return json.loads((art/'models'/(path+'.json')).read_text())
    @cache
    def dimensions_of(tile):
        png = (art/'textures'/(tile+'.png')).read_bytes()
        assert png.startswith(b'\x89PNG\r\n\x1a\n')
        return unpack('>II',png[16:24])
    if art.name == 'machinometry':
        tool = load('machinometry:item/gauge_configurator')
        for box in tool['elements']:
            for side, face in box['faces'].items():
                ref = tool['textures'][face['texture'][1:]]
                assert dimensions_of(ref.split(':')[1]) == (16,16)
                u,v,x,y = face['uv']
                assert (x-u,y-v) == tuple(box['to'][a]-box['from'][a] for a in AXES[side]), box
    checked = set()
    designs = {}
    fronts = {}

    count = 0
    for f in (art/'blockstates').glob('*.json'):
        data = json.loads(f.read_text())
        if 'multipart' in data:
            variants = {','.join(k+'='+v for k,v in part['when'].items()): part['apply']
                        for part in data['multipart']}
            expected = 16 if f.stem == 'belt_throughput_meter' else 24
            assert len(variants) == len(data['multipart']) == expected, f
        else:
            variants = data['variants']
        if art.name == 'machinometry':
            for face, pitch in [('up', 270), ('down', 90)]:
                assert variants.get('facing='+face) == dict(variants['facing=north'], x=pitch), f
            if f.stem.endswith('_flow_meter'):
                # FACING is the output. Check the flange assignments and every
                # transform so a horizontal rotation cannot invert the symbols.
                for face, pitch, yaw in [('north',0,0), ('east',0,90), ('south',0,180),
                                         ('west',0,270), ('up',270,0), ('down',90,0)]:
                    placed = variants['facing='+face]
                    assert (placed['x'], placed['y']) == (pitch,yaw), (f,face)
                    meter = load(placed['model'])
                    for side,edge,z,role in [('north','from',0,'send'), ('south','to',16,'receive')]:
                        outer = [part['faces'][side]['texture'] for part in meter['elements']
                                 if part[edge][2] == z and side in part['faces']]
                        assert outer == ['#'+role], (f,face,side)
                        assert meter['textures'][role].endswith('/'+role)
        for key, state in variants.items():
            count += 1
            if state['model'] in checked:
                continue
            checked.add(state['model'])
            model = load(state['model'])
            palette = model['textures']
            if 'elements' not in model:
                model = load(model['parent'])
                palette = model['textures'] | palette
            elements = model['elements']
            if state['model'].endswith('/belt_saddle'):
                for e in elements:
                    assert 16 <= e['from'][2] < e['to'][2] <= 32 and e['to'][1] <= 13
                    assert e['to'][1] <= 3 or e['to'][2] <= 17 or e['from'][2] >= 31, (f,key,e)
            elif 'clamp=' in key:
                # The outside of the holder can enter the adjacent cell. Its
                # bore must never intersect the pipe or swept shaft volume.
                transverse = 0 if state['model'].endswith('_vertical') else 1
                radius = 3 if art.name == 'machinometry_mekanism' else 4 if 'pipe_clamp' in state['model'] else 5
                for e in elements:
                    assert 16 <= e['from'][2] < e['to'][2] <= 32
                    assert any(e['to'][i] <= c-radius or e['from'][i] >= c+radius
                               for i,c in [(transverse,8),(2,24)]), (f,key,e)
            elif art.name != 'machinometry':
                assert palette['lamp'].endswith('/alert') == key.endswith('powered=true'), (f,key)
                assert any(e['faces'].get('north', {}).get('texture') == '#lamp' for e in elements)
                if key.endswith('powered=false'):
                    design = json.dumps(model, sort_keys=True)
                    assert design not in designs, (f, designs.get(design))
                    designs[design] = f
                    front = tuple((tuple(e['from']), tuple(e['to']), palette[e['faces']['north']['texture'][1:]])
                                  for e in elements if e['from'][2] == 2)
                    assert front not in fronts, (f, fronts.get(front))
                    fronts[front] = f
                # Keep the needle hub and the complete numeric legend over glass.
                glass = {(x,y) for e in elements if e['from'][2] == 2
                         and e['faces'].get('north', {}).get('texture') == '#face'
                         for x in range(e['from'][0],e['to'][0])
                         for y in range(e['from'][1],e['to'][1])}
                assert all((x,y) in glass for x in range(4,12) for y in range(4,10)), (f,key)
            for a,b in combinations(elements,2):
                overlap = [min(a['to'][i],b['to'][i])-max(a['from'][i],b['from'][i]) for i in range(3)]
                assert min(overlap) <= 0, (f,key,a['name'],b['name'])
            for element in elements:
                dimensions = [hi-lo for lo,hi in zip(element['from'],element['to'])]
                assert all(0 <= d <= 16 and type(d) is int for d in dimensions)
                assert min(dimensions) > 0
                if element['name'] == 'Bezel':
                    assert element['faces']['north']['uv'] == [1,1,15,13]
                # The boxes cannot overlap, so the contact areas are disjoint.
                for side, (i,j) in AXES.items():
                    axis = 3-i-j
                    start,end = ('from','to') if side in ('east','south','up') else ('to','from')
                    covered = 0
                    for other in elements:
                        if other[start][axis] == element[end][axis]:
                            def span(k):
                                return max(0, min(other['to'][k], element['to'][k])
                                           - max(other['from'][k], element['from'][k]))
                            covered += span(i)*span(j)
                    assert (side in element['faces']) == (covered < dimensions[i]*dimensions[j]), (f,key,element['name'],side)
                for side,face in element['faces'].items():
                    ns, tile = palette[face['texture'][1:]].split(':')
                    assert ns == art.name
                    assert dimensions_of(tile) == (16,16)
                    u,v,x,y = face['uv']
                    if face['texture'] in ('#symbol', '#send', '#receive'):
                        # Keep the complete ten-pixel inlay and a border on all four sides.
                        assert u <= 2 and v <= 2 and x >= 14 and y >= 14, (f, element['name'], side)
                    assert all(type(n) is int and 0<=n<=16 for n in (u,v,x,y))
                    if side == 'north' and face['texture'] == '#face':
                        assert [u,v,x,y] == [16-element['to'][0], 16-element['to'][1],
                                             16-element['from'][0], 16-element['from'][1]], (f,key,element)
                    assert x > u and y > v and (x-u,y-v) == tuple(dimensions[i] for i in AXES[side]), (f,key,face)
    assert count > 0
    print(repo, count, 'states with one texel per model pixel')


if __name__ == '__main__':
    for repo in sys.argv[1:]:
        verify(Path(repo))
