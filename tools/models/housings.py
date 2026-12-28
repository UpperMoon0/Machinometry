"""Compile the workshop tiles into native-resolution, box-model instruments."""
import argparse
import json
import re
import shutil
import subprocess
from itertools import product
from pathlib import Path

TILES = Path(__file__).parent / 'tiles'
MATERIALS = 'iron steel copper enamel oak teal violet cyan brass_dial teal_dial violet_dial cyan_dial enamel_dial vent alert ready'.split()
EMBLEMS = 'cog bolt drop heat parcel network processor hazard send receive disks hammer warning clock snow flask'.split()
FINISH = {
    'machinometry': ('steel', 'copper', 'enamel_dial'),
    'machinometry_create': ('walnut', 'gilt', 'brass_dial'),
    'machinometry_mekanism': ('armor', 'turquoise', 'teal_dial'),
    'machinometry_ae2': ('quartz', 'crystal', 'violet_dial'),
    'machinometry_refined_storage': ('porcelain', 'azure', 'cyan_dial'),
}
DIRECTIONS = [('north',0,0), ('east',0,90), ('south',0,180), ('west',0,270),
              ('up',270,0), ('down',90,0)]


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(',', ':')) + '\n')


def symbol(name):
    for pattern, icon in [
        ('disk_depletion', 'clock'), ('matrix_input|matrix_output', 'bolt'),
        ('chemical_consumption', 'receive'), ('chemical_production', 'send'),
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


# Physical hardware around the shoulder. Input and output selectors sit on
# opposite sides, reserve displays use paired tabs and rate meters use ribs.
FITTINGS = {
    'inlet': 'chemical_consumption item_insertion antimatter_stock insertion matrix_input energy_supply boiler_water_gauge '
             'channel_usage coolant_level kinetic_load_meter chemical_tank node_activity',
    'outlet': 'crafting_backlog chemical_production item_extraction extraction matrix_output energy_consumption boiler_heat_gauge '
              'channel_capacity coolant_heating generator_output_meter chemical_flow',
    'rack': 'item_disk_exhaustion fluid_insertion cell_occupancy cpu_usage disk_occupancy qio_types factory_lanes '
            'cable_buffer inventory_gauge boiler_level_gauge network_activity_gauge',
    'collar': 'crafter_slots fluid_disk_exhaustion fluid_extraction storage_bytes energy_reserve matrix_capacity '
              'fluid_tank_gauge fusion_plasma turbine_rotation gas_tank precision_tachometer grid_nodes',
    'shield': 'crafting_errors selected_item_stock network_status storage_types fission_damage nuclear_waste saturation_alarm '
              'controller_status sps_processing press_cycle_gauge machine_activity stress_load_gauge',
    'crown': 'item_capacity item_disk_capacity crafting_memory factory_status_gauge matrix_output_fe '
             'stress_capacity_gauge fission_temperature pigment_tank pattern wireless_access',
    'ports': 'wireless_range fluid_capacity fluid_disk_capacity network_uptime engine_efficiency_meter cable_flow '
             'turbine_production fusion_injection slurry_tank machine_uptime_meter stock_link_indicator',
    'rails': 'external_item_storage item_disk_depletion stock item_stock crafting_monitor energy_buffer factory_power infusion_tank '
             'boiler_temperature p2p_channels factory_cycles package_logistics_meter',
    'guard': 'cpu_alarm fluid_disk_depletion active_jobs completion fluid_stock pattern_index energy_demand antimatter_rate generator_output '
             'railway_cargo_meter pump_pressure_gauge evaporation_rate',
    'pins': 'crafting_progress exhaustion device_counter '
            'radioactive_content pump_flow_meter',
}



# A band is bounded by its lower and upper Y, inset on X and rim material.
RIMS = {
    'create': [(1,2,5,'trim'), (2,3,3,'trim'), (3,5,2,'trim'), (5,11,1,'trim'),
               (11,13,2,'trim'), (13,14,3,'trim'), (14,15,5,'trim')],
    'mekanism': [(1,3,3,'vent'), (3,4,2,'body'), (4,12,1,'steel'),
                 (12,14,2,'body'), (14,15,3,'steel')],
    'ae2': [(1,2,2,'body'), (2,5,1,'body'), (5,11,2,'vent'),
            (11,14,1,'body'), (14,15,2,'body')],
    'refined_storage': [(1,3,1,'body'), (3,13,1,'steel'), (13,15,1,'body')],
}
# Side casting, connector, unpowered lens
PARTS = {'create': ('andesite','walnut','andesite'),
         'mekanism': ('armor','louvers','lime'),
         'ae2': ('voidstone','fluix','crystal'),
         'refined_storage': ('titanium','lcd','azure')}


def front(box, family):
    for low, high, inset, rim in RIMS[family]:
        def band(x, end):
            box('Dial rim', [x,low,2], [end,high,4], rim, north='face')
        if low == (14 if family == 'create' else 1):
            start = 6
            band(inset, start)
            box('Relay window', [start,low,2], [16-start,high,4], 'lamp')
            band(16-start, 16-inset)
        else:
            band(inset, 16-inset)


def housing(name, base, family):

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
    if base:
        box('Bezel',[1,3,2],[15,15,4],'trim',north='face')
        for x in (1,10):
            box('Lower bezel',[x,1,2],[x+5,3,4],'trim',north='face')
        box('Pilot light',[6,1,2],[10,3,4],'lamp')
    else:
        front(box, family)
    box('Shoulder',[2,2,4],[14,14,5],'steel')
    hardware = next((k for k,v in FITTINGS.items() if name in v.split()), 'plain')
    if hardware in ('inlet', 'outlet', 'ports', 'collar'):
        for x in (1,14):
            if (hardware=='inlet' and x==1) or (hardware=='outlet' and x==14):
                continue
            box('Terminal',[x,5,4],[x+1,11,5],'trim')
    if hardware in ('rack','collar','crown','rails','pins'):
        for x in {'rack':(3,6,9,12),'collar':(5,9),'crown':(6,8),'rails':(2,12),'pins':(4,7,10)}[hardware]:
            box('Crown lug',[x,14,4],[x+2,15,5],'trim')
    if hardware in ('shield','guard','rails','pins','rack'):
        for x in (1,14):
            for y in ((2,6,10) if hardware in ('pins','rack') else (2,11)):
                box('Lock',[x,y,4],[x+1,y+3,5],'steel' if hardware=='shield' else 'trim')
    if hardware in ('shield','crown','guard','ports'):
        box('Latch',[4,1,4],[12,2,5],'vent' if hardware=='guard' else 'trim')
    box('Movement',[3,3,5],[13,13,14],'body',west='symbol',east='symbol',up='symbol')
    box('Mounting plate',[2,2,14],[14,14,16],'steel',south='symbol')
    if family == 'create':
        for z in (5,12):
            for y in (2,13):
                box('Brass collar',[2,y,z],[14,y+1,z+2],'trim')
            for x in (2,13):
                box('Stave',[x,3,z],[x+1,13,z+2],'steel')
        for x in (1,13):
            box('Winding hub',[x,6,7],[x+2,10,11],'trim')
    elif family == 'mekanism':
        for x in (1,13):
            box('Heat sink',[x,4,6],[x+2,12,13],'vent')
            box('Light pipe',[x,5,5],[x+2,11,6],'trim')
        for y in (1,13):
            for z in (6,9,12):
                box('Cooling rib',[4,y,z],[12,y+2,z+1],'steel')
    elif family == 'ae2':
        for x in (1,13):
            for y in (2,10):
                box('Quartz socket',[x,y,5],[x+2,y+4,13],'body')
            box('Fluix link',[x+int(x==1),6,5],[x+1+int(x==1),10,14],'vent')
            box('Crystal',[x+int(x==13),7,7],[x+1+int(x==13),9,10],'trim')
        for y in (2,13):
            box('Bus',[3,y,6],[13,y+1,9],'trim')
    elif family == 'refined_storage':
        for y in (1,13):
            box('Ceramic cover',[1,y,5],[15,y+2,12],'body')
        for x in (2,13):
            box('Backplane',[x,3,5],[x+1,13,13],'steel')
        for x in (1,14):
            for y in (4,7,10):
                box('Drive rail',[x,y,5],[x+1,y+2,12],'body',up='trim')
    elif icon in ('heat','snow','bolt','hazard','warning'):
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


MARKS = [(12,5),(13,7),(13,9),(12,11),(10,12),(8,13),(7,13),
         (5,12),(3,11),(2,9),(2,7),(3,5)]


def cull_interior(elements):
    """Cull a quad only when another solid covers every unit of its exterior."""
    filled = set()
    for part in elements:
        filled.update(product(*(range(a,b) for a,b in zip(part['from'], part['to']))))
    for part in elements:
        for axis, pair in enumerate((('west','east'),('down','up'),('north','south'))):
            for positive, face in enumerate(pair):
                spans = [range(a,b) for a,b in zip(part['from'], part['to'])]
                spans[axis] = [part['to'][axis] if positive else part['from'][axis] - 1]
                if all(cell in filled for cell in product(*spans)):
                    part['faces'].pop(face, None)
    return [part for part in elements if part['faces']]


def compile_mod(repo):
    assets = next((repo/'shared').glob('**/assets/machinometry*/blockstates')).parent
    namespace = assets.name
    body, trim, face = FINISH[namespace]
    base = namespace == 'machinometry'
    prefix = namespace+':block/'
    used = {'alert'} if base else set()
    textures = assets/'textures/block'
    textures.mkdir(parents=True, exist_ok=True)
    for item in sorted((assets/'models/item').glob('*.json')):
        state = assets/'blockstates'/item.name
        name = state.stem
        roles = dict(paint='iron' if base else 'enamel', hot='alert', particle=body, body=body, trim=trim, face=face, lamp='ready',
                     steel='steel', iron='iron', vent='vent', symbol=symbol(name),
                     send='send', receive='receive')
        family = namespace.removeprefix('machinometry_')
        if not base:
            roles['steel'], roles['vent'], roles['lamp'] = PARTS[family]
        elements = cull_interior(housing(name, base, family))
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
        if tile == face:
            subprocess.run(['java', str(TILES.parent/'PackScale.java'), str(TILES), face,
                            'iron' if base else {'create':'ivory', 'mekanism':'lime',
                            'ae2':'quartz', 'refined_storage':'azure'}[family], 'iron' if base else 'alert',
                            str(folder/(tile+'.png')), *[str(n) for xy in MARKS for n in xy]], check=True)
        else:
            shutil.copyfile(TILES/(tile+'.png'),folder/(tile+'.png'))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repositories', nargs='+', type=Path)
    for repository in parser.parse_args().repositories:
        compile_mod(repository)
