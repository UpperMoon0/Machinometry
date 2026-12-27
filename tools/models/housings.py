"""Compile the workshop tiles into native-resolution, box-model instruments."""
import argparse
import json
import re
import shutil
from pathlib import Path

TILES = Path(__file__).parent / 'tiles'
MATERIALS = 'iron steel copper enamel oak teal violet cyan brass_dial teal_dial violet_dial cyan_dial enamel_dial vent alert ready'.split()
EMBLEMS = 'cog bolt drop heat parcel network processor hazard send receive disks hammer warning clock snow flask'.split()
FINISH = {
    'machinometry': ('steel', 'copper', 'enamel_dial'),
    'machinometry_create': ('oak', 'copper', 'brass_dial'),
    'machinometry_mekanism': ('iron', 'teal', 'teal_dial'),
    'machinometry_ae2': ('steel', 'violet', 'violet_dial'),
    'machinometry_refined_storage': ('enamel', 'cyan', 'cyan_dial'),
}
DIRECTIONS = [('north',0,0), ('east',0,90), ('south',0,180), ('west',0,270),
              ('up',270,0), ('down',90,0)]


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(',', ':')) + '\n')


def symbol(name):
    for pattern, icon in [
        ('damage|overstress|saturation|exhaustion|alarm', 'warning'),
        ('input|insertion', 'receive'), ('output|extraction', 'send'),
        ('coolant_level', 'snow'), ('fission|fusion|radioactive|nuclear|antimatter', 'hazard'),
        ('temperature|heat|burn|plasma|boiler|evaporation', 'heat'),
        ('fluid|water|pump|^tank', 'drop'), ('energy|cable|matrix|power|generator', 'bolt'),
        ('chemical|pigment|slurry|gas|infusion|sps', 'flask'),
        ('uptime|progress|cycle|completion', 'clock'), ('disk|storage|cell|memory|qio', 'disks'),
        ('cpu|craft|pattern|job|backlog|factory|controller', 'processor'),
        ('miner|processing|press', 'hammer'), ('item|package|cargo|stock|inventory|belt', 'parcel'),
        ('network|status|node|device|activity|channel|wireless|grid', 'network')]:
        if re.search(pattern, name):
            return icon
    return 'cog'


def housing(name, base):
    elements = []
    icon = symbol(name)
    def box(label, a, b, material, **skins):
        faces = {}
        for side, axes in [('north',(0,1)), ('south',(0,1)), ('east',(2,1)),
                           ('west',(2,1)), ('up',(0,2)), ('down',(0,2))]:
            surface = skins.get(side, material)
            width, height = (b[axis]-a[axis] for axis in axes)
            u, v = (16-width)//2, (16-height)//2
            if surface == 'face':
                # Adjacent sections crop one continuous dial, viewed from -Z.
                u, v = 16-b[0], 16-b[1]
            faces[side] = dict(texture='#'+surface, uv=[u,v,u+width,v+height])
        elements.append({'name':label,'from':a,'to':b,'faces':faces})

    inline = base and name.endswith('_flow_meter')
    if inline:
        box('Outfeed flange',[1,1,0],[15,15,2],'trim',north='send')
        box('Intake flange',[1,1,14],[15,15,16],'steel',south='receive')
        box('Meter chamber',[2,2,2],[14,14,14],'body',west='receive',east='send',up='symbol')
        for z in (3,11):
            box('Retaining band',[1,3,z],[2,13,z+2],'trim')
            box('Retaining band',[14,3,z],[15,13,z+2],'trim')
        return elements
    # Recessed face, split to accommodate a real state-dependent indicator.
    box('Bezel',[1,3,2],[15,15,4],'trim',north='face')
    for x in (1,10):
        box('Lower bezel',[x,1,2],[x+5,3,4],'trim',north='face')
    box('Pilot light',[6,1,2],[10,3,4],'lamp')
    box('Shoulder',[2,2,4],[14,14,5],'steel')
    box('Movement',[3,3,5],[13,13,14],'body',west='symbol',east='symbol',up='symbol')
    box('Mounting plate',[2,2,14],[14,14,16],'steel',south='symbol')
    if icon in ('heat','snow','bolt','hazard','warning'):
        # Top/bottom cooling fins with an unobstructed diagnostic window.
        n = 2 + sum(name.encode()) % 3
        for z in range(6,6+2*n,2):
            for y in (1,13):
                box('Cooling fin',[2,y,z],[14,y+2,z+1],'trim')
        for x in (1,13):
            box('Shield',[x,4,8],[x+2,12,11],'vent')
    elif icon in ('flask','drop','clock','cog'):
        for x in (1,13):
            box('Sight tube',[x,5,8],[x+2,11,10],'trim')
            for y in (3,11):
                box('Ferrule',[x,y,7],[x+2,y+2,11],'steel')
        for x in (4,10):
            box('Brace',[x,1,6],[x+2,3,13],'trim')
    elif icon in ('network','processor','disks','receive','send'):
        for y in (1,13):
            box('Board',[2,y,6],[14,y+2,13],'iron',up='symbol')
        for x in (1,13):
            for y in (4,7,10):
                box('Slot',[x,y,6],[x+2,y+1,13],'trim')
    else:
        for x in (1,13):
            box('Handle',[x,2,8],[x+2,14,10],'trim')
        for z in (6,11):
            for y in (1,13):
                box('Clamp',[3,y,z],[13,y+2,z+2],'steel')
    return elements


def compile_mod(repo):
    assets = next((repo/'shared').glob('**/assets/machinometry*/blockstates')).parent
    namespace = assets.name
    body, trim, face = FINISH[namespace]
    base = namespace == 'machinometry'
    prefix = namespace+':block/'
    used = set()
    textures = assets/'textures/block'
    textures.mkdir(parents=True, exist_ok=True)
    for state in sorted((assets/'blockstates').glob('*.json')):
        name = state.stem
        roles = dict(particle=body, body=body, trim=trim, face=face, lamp='ready',
                     steel='steel', iron='iron', vent='vent', symbol=symbol(name),
                     send='send', receive='receive')
        elements = housing(name, base)
        refs = {f['texture'][1:] for e in elements for f in e['faces'].values()} | {'particle'}
        if base and 'lamp' in refs:
            roles['lamp']='iron'
        mapping = {k:prefix+'workshop/'+v for k,v in roles.items() if k in refs}
        used.update(roles[k] for k in refs)
        write(assets/'models/block'/state.name, dict(parent='minecraft:block/block',
              textures=mapping, elements=elements))
        if not base:
            used.add('alert')
            write(assets/'models/block'/(name+'_alarm.json'),dict(parent=prefix+name,
                  textures={'lamp':prefix+'workshop/alert'}))
        variants = {}
        for direction,x,y in DIRECTIONS[:4 if base else 6]:
            for on in ([False] if base else [False,True]):
                key='facing='+direction+('' if base else ',powered='+str(on).lower())
                variants[key]=dict(model=prefix+name+('_alarm' if on else ''),x=x,y=y)
        write(state,dict(variants=variants))
    folder=textures/'workshop'
    folder.mkdir(exist_ok=True)
    for tile in sorted(used):
        shutil.copyfile(TILES/(tile+'.png'),folder/(tile+'.png'))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repositories', nargs='+', type=Path)
    for repository in parser.parse_args().repositories:
        compile_mod(repository)
