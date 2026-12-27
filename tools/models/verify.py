"""Check each resolved state including inherited alarm materials."""
from pathlib import Path
import sys
import json
from itertools import combinations
from struct import unpack

AXES = dict(north=(0,1),south=(0,1),west=(2,1),east=(2,1),up=(0,2),down=(0,2))


def verify(repo):
    art = next((repo/'shared').glob('**/assets/machinometry*/blockstates')).parent
    def load(ref):
        namespace, path = ref.split(':')
        assert namespace == art.name
        return json.loads((art/'models'/(path+'.json')).read_text())
    count = 0
    for f in (art/'blockstates').glob('*.json'):
        for key, state in json.loads(f.read_text())['variants'].items():
            count += 1
            model = load(state['model'])
            palette = model['textures']
            if 'elements' not in model:
                model = load(model['parent'])
                palette = model['textures'] | palette
            elements = model['elements']
            for a,b in combinations(elements,2):
                overlap = [min(a['to'][i],b['to'][i])-max(a['from'][i],b['from'][i]) for i in range(3)]
                assert min(overlap) <= 0, (f,key,a['name'],b['name'])
            for element in elements:
                dimensions = [hi-lo for lo,hi in zip(element['from'],element['to'])]
                assert all(0 < d <= 16 and type(d) is int for d in dimensions)
                for side,face in element['faces'].items():
                    ns, tile = palette[face['texture'][1:]].split(':')
                    assert ns == art.name
                    png = (art/'textures'/(tile+'.png')).read_bytes()
                    assert unpack('>II',png[16:24]) == (16,16)
                    u,v,x,y = face['uv']
                    assert all(type(n) is int and 0<=n<=16 for n in (u,v,x,y))
                    assert (x-u,y-v) == tuple(dimensions[i] for i in AXES[side]), (f,key,face)
    assert count > 0
    print(repo, count, 'states with one texel per model pixel')


if __name__ == '__main__':
    for repo in sys.argv[1:]:
        verify(Path(repo))
