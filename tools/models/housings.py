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


# Functional castings. The cut-outs and enamel keys face the viewer, including
# on floor and ceiling installations where side emblems cannot be seen.
CASTINGS = {
    'race': 'precision_tachometer turbine_rotation network_uptime',
    'bridge': 'stress_load_gauge factory_power matrix_input energy_consumption channel_usage energy_demand insertion item_insertion chemical_consumption',
    'arch': 'energy_gauge stress_capacity_gauge matrix_capacity item_capacity item_disk_capacity channel_capacity energy_reserve energy_buffer',
    'trip': 'overstress_indicator cpu_alarm crafting_errors fission_damage saturation saturation_alarm radioactive_content nuclear_waste',
    'coil': 'generator_output_meter generator_output matrix_output energy_supply cable_flow turbine_production extraction item_extraction chemical_production',
    'cradle': 'kinetic_load_meter matrix_output_fe cable_buffer engine_efficiency_meter coolant_heating',
    'clockwork': 'machine_uptime_meter press_cycle_gauge factory_cycles completion crafting_progress miner_remaining exhaustion item_disk_depletion fluid_disk_depletion',
    'rail': 'belt_throughput_meter railway_cargo_meter external_item_storage p2p_channels stock_link_indicator grid_nodes device_counter',
    'rack': 'inventory_gauge network_activity_gauge cell_occupancy disk_occupancy factory_lanes crafter_slots storage_types qio_types backlog crafting_backlog',
    'piston': 'mechanical_processing_meter boiler_level_gauge cpu_usage sps_processing active_jobs crafting_monitor',
    'tube': 'pump_flow_meter chemical_flow fluid_insertion fluid_extraction fusion_injection evaporation_rate boiler_rate antimatter_rate',
    'valve': 'pump_pressure_gauge chemical_tank infusion_tank gas_tank slurry_tank pigment_tank fluid_capacity fluid_disk_capacity',
    'vessel': 'tank_gauge boiler_water_gauge fluid_tank_gauge coolant_level fluid_stock fluid_disk_exhaustion',
    'radiator': 'boiler_heat_gauge boiler_temperature fission_temperature fusion_plasma fission_burn',
    'cabinet': 'package_logistics_meter pattern pattern_index crafting_memory storage_bytes qio_storage antimatter_stock stock item_stock selected_item_stock item_disk_exhaustion',
    'beacon': 'factory_status_gauge machine_activity controller_status network_status node_activity wireless_access wireless_range',
}
CAST = {name: style for style,names in CASTINGS.items() for name in names.split()}

# Inset at the foot, bottom corners, side, upper corners and crown.
OUTLINES = {
    'bridge': (1,1,2,2,2), 'arch': (1,1,1,3,5), 'trip': (5,3,1,1,1),
    'coil': (3,2,1,2,3), 'cradle': (2,2,2,1,1), 'clockwork': (4,2,1,2,4),
    'rail': (1,1,2,1,1), 'rack': (2,1,1,1,2), 'piston': (2,2,1,3,3),
    'tube': (4,2,1,2,4), 'valve': (1,2,2,2,1), 'vessel': (3,1,1,1,3),
    'radiator': (1,2,1,2,1), 'cabinet': (1,1,1,1,1), 'beacon': (3,2,2,2,3)
}


def accent(name, family):
    # Coloured inlays identify the measured medium even with the needle hidden.
    for pattern, tile in [
        ('^chemical_flow$|^stock$|^crafting_progress$', 'ready'),
        ('^fluid_tank_gauge$|^fluid_disk_exhaustion$', 'steel'),
        ('^tank_gauge|evaporation_rate|pressure|coolant|fluid|boiler_water', 'cyan'),
        ('^generator_output$|crafter_slots|storage_types|active_jobs|stock_link|factory_lanes|controller_status|selected_item_stock|chemical_tank|fusion_injection', 'teal'),
        ('^energy_reserve$|matrix_output_fe|cable_flow|completion|crafting_memory|^stock$|radioactive_content|boiler_temperature|^energy_gauge$', 'gilt'),
        ('^inventory_gauge$|disk_occupancy|^network_status$|boiler_rate|^exhaustion$|saturation|^matrix_output$', 'ivory'),
        ('fission_burn|^pump_flow_meter$|fluid_tank_gauge|railway_cargo_meter|channel_usage', 'iron'),
        ('fusion_plasma|^cpu_usage$|^pattern$|^qio_types$|infusion_tank', 'violet'),
        ('pigment_tank|cable_buffer|^network_activity_gauge$|nuclear_waste|^cell_occupancy$', 'lime'),
        ('damage|alarm|overstress|crafting_errors|saturation|heat|burn|temperature|plasma|kinetic_load|consumption|stress_load|press_cycle', 'copper'),
        ('pigment|infusion|antimatter|pattern|crafting_memory|factory_status', 'violet'),
        ('slurry|pressure|energy_demand|external|railway|backlog|stock_link', 'iron'),
        ('water|fluid|coolant|pump_flow|chemical_flow|channel|p2p|wireless', 'cyan'),
        ('nuclear|radioactive|gas_tank|chemical_tank|capacity|reserve|uptime|supply|chemical_production', 'ready'),
        ('generator|power|energy|matrix_output|machine_activity|cable|network_activity', 'gilt'),
        ('package|belt|item_stock|insertion|extraction|progress|processing|cycles', 'ivory')]:
        if re.search(pattern, name):
            return tile
    return 'copper' if family == 'machinometry' else FINISH['machinometry_'+family][1]


# The ME and RS series share physical cues for memory banks, network
# repeaters and indexed slots. Keep the calibrated window clear in every row.
STORAGE_PROFILES = {
    # A broad intake at the crown and a broad discharge at the foot.
    'fluid_insertion': ('intake', (5,3,1,1,1)),
    'fluid_extraction': ('discharge', (1,1,1,3,5)),
    'channel_usage': ('bus', (2,1,1,2,4)),
    'network_status': ('relay', (1,1,2,3,5)),
    'crafting_memory': ('bank', (2,2,1,1,1)),
    'exhaustion': ('timer', (2,3,1,3,2)),
    'storage_bytes': ('bank', (4,2,1,2,1)),
    'storage_types': ('slots', (3,2,1,1,2)),
    'saturation_alarm': ('siren', (2,3,2,1,1)),
    'pattern_index': ('slots', (2,2,2,1,1)),
    'crafter_slots': ('slots', (1,1,1,3,4)),
    'disk_occupancy': ('bank', (2,2,1,2,2)),
    'item_stock': ('bin', (1,1,2,3,3)),
}


def storage_mechanism(box, name):
    profile = STORAGE_PROFILES[name][0]
    box('Backplane',[3,3,5],[13,13,14],'steel')
    if profile in ('intake', 'discharge'):
        # Paired sight glasses terminate in the broad end of the housing.
        y = 13 if profile == 'intake' else 1
        for x in (1,13):
            box('Sight glass',[x,5,7],[x+2,11,11],'accent')
            for cap in (3,11):
                box('Ferrule',[x,cap,6],[x+2,cap+2,12],'body')
        for z in (6,10):
            box('Collector',[1,y,z],[15,y+2,z+2],'trim',up='accent',down='accent')
    elif profile == 'bus':
        for x in (1,13):
            for y in (3,6,9,12):
                box('Channel tap',[x,y,6],[x+2,y+1,13],'trim',up='accent')
        for z in (7,11):
            box('Bus bridge',[3,13,z],[13,15,z+1],'body')
    elif profile == 'relay':
        for x in (2,12):
            box('Antenna base',[x,13,7],[x+2,15,13],'body')
        for x in (1,13):
            box('Repeater',[x,5,7],[x+2,11,12],'vent',up='accent')
        box('Link bridge',[4,13,9],[12,14,11],'trim')
    elif profile == 'bank':
        # Parallel modules across the top, with exposed contacts at both ends.
        count = {'crafting_memory': 2, 'storage_bytes': 3, 'disk_occupancy': 4}[name]
        for z in range(6,6+count*2,2):
            box('Memory module',[2,13,z],[14,15,z+1],'body',up='trim')
            for x in (1,13):
                box('Edge connector',[x,4,z],[x+2,13,z+1],'trim',down='accent')
    elif profile == 'timer':
        for x in (1,13):
            for y in (3,11):
                box('Timer cap',[x,y,6],[x+2,y+2,13],'body')
            box('Time column',[x,5,8],[x+2,11,11],'accent')
        box('Clock winding',[5,13,8],[11,15,11],'trim')
    elif profile == 'slots':
        for y in range(3,13,2 if name=='crafter_slots' else 3):
            for x in (1,13):
                box('Card tray',[x,y,6],[x+2,y+1,13],'body',up='accent')
        box('Index spine',[6,13,5],[10,14,14],'trim')
    elif profile == 'siren':
        box('Warning bar',[2,13,6],[14,15,10],'body',up='lamp')
        for x in (1,13):
            for z in (7,10):
                box('Sounder fin',[x,4,z],[x+2,12,z+1],'trim')
    elif profile == 'bin':
        for y in (1,13):
            box('Stock shelf',[2,y,6],[14,y+2,13],'body',up='accent')
        for x in (1,13):
            box('Stack strap',[x,3,8],[x+2,13,11],'trim')


# Keep the face clear while exposing distinctive side profiles in the Mekanism lineup.
MEK_RIMS = {
    'qio_types': (2,2,1,2,4), 'cable_flow': (2,1,1,2,5),
    'chemical_consumption': (4,2,2,1,2), 'chemical_production': (2,1,2,2,4),
    'nuclear_waste': (3,2,1,2,2), 'evaporation_rate': (1,1,2,1,2),
}


def mek_mechanism(box, name):
    box('Shielded core',[3,3,5],[13,13,14],'steel')
    if name == 'qio_types':
        for z in (6,9,12):
            box('Frequency card',[4,13,z],[12,15,z+1],'accent',up='trim')
        for x in (1,13):
            for y in (4,7,10):
                box('Index slot',[x,y,6],[x+2,y+1,13],'vent')
    elif name == 'cable_flow':
        for z in (6,11):
            for x in (1,13):
                box('Insulated bus',[x,3,z],[x+2,13,z+2],'trim')
            for y in (1,13):
                box('Conductor',[4,y,z],[12,y+2,z+2],'accent')
        box('Cooling slot',[4,13,8],[12,14,11],'vent')
    elif name.startswith('chemical_'):
        inlet = name == 'chemical_consumption'
        for x in (1,13):
            box('Reaction column',[x,4,7],[x+2,12,11],'accent')
            for y in (2,12):
                box('Compression nut',[x,y,6],[x+2,y+2,12],'trim')
        y = 13 if inlet else 1
        box('Intake' if inlet else 'Outlet',[4,y,6],[12,y+2,13],'vent',up='trim',down='trim')
    elif name == 'nuclear_waste':
        for x in (1,13):
            box('Radiation shield',[x,2,5],[x+2,14,14],'body',up='accent')
        for z in (5,12):
            for y in (1,13):
                box('Cask seal',[3,y,z],[13,y+2,z+2],'trim')
    elif name == 'evaporation_rate':
        for z in (5,7,9,11,13):
            for x in (1,13):
                box('Evaporator fin',[x,4,z],[x+2,12,z+1],'vent',up='accent')
        for x in (4,9):
            box('Vapour duct',[x,13,6],[x+3,15,13],'trim')


def front(box, family, name):
    style = CAST[name]
    if style == 'race':
        bands = RIMS[family]
    else:
        foot, base, side, upper, crown = STORAGE_PROFILES[name][1] if name in STORAGE_PROFILES else MEK_RIMS.get(name, OUTLINES[style])
        bands = [(1,2,foot,'steel'),(2,4,base,'body'),(4,12,side,'trim'),
                 (12,14,upper,'body'),(14,15,crown,'steel')]
    for low, high, inset, rim in bands:
        def band(x, end, surface='face', label='Dial rim'):
            if end > x:
                box(label, [x,low,2], [end,high,4], rim if surface=='face' else surface, north=surface)
        if low in (1,14):
            alarm = low == (14 if family == 'create' else 1)
            if style == 'race':
                band(inset,6)
                band(6,10,'lamp' if alarm else 'face')
                band(10,16-inset)
                continue
            key = 'accent' if not alarm else ('trim' if style in ('arch','coil','tube') else 'steel')
            if name in ('fluid_insertion', 'fluid_extraction') and inset == 1:
                key = 'ivory'
            band(inset, 6, key, 'Scale key')
            band(6,10,'lamp' if alarm else ('vent' if style in ('trip','rail','rack','radiator') else 'trim'),
                 'Relay window' if alarm else 'Index plate')
            band(10,16-inset,key,'Scale key')
        elif low in (2,12):
            # Preserve every graduation on the upper arc. Recess the corners.
            stop = 4 if low==12 else (6 if style in ('bridge','cabinet','rail','rack','valve') else 4)
            material = 'accent' if (low==12) == (style in ('trip','arch','beacon','piston','coil','radiator')) else rim
            # Directional meters have a ceramic key on the corresponding port.
            port = 'ivory' if low == 2 else material
            if (name == 'fluid_insertion' and low == 12) or (name == 'fluid_extraction' and low == 2):
                material = port = 'ivory'
            left = port if 'extraction' in name else material
            right = port if 'insertion' in name else material
            band(inset,stop,left,'Corner block')
            band(stop,16-stop)
            band(16-stop,16-inset,right,'Corner block')
        elif low == 4 and inset == 1:
            edge = 'accent' if style in ('tube','coil','vessel','radiator','trip') else 'body'
            band(1,2,edge,'Left channel')
            band(2,14)
            band(14,15,edge,'Right channel')
        else:
            band(inset,16-inset)


def mechanism(box, name):
    style = CAST[name]
    # Interchangeable rear mechanisms stop at the common mounting plane.
    if style in ('race','clockwork','coil','cradle'):
        box('Bearing barrel',[4,4,5],[12,12,14],'body')
        for z in (5,11):
            for y in (2,12):
                box('Bearing strap',[4,y,z],[12,y+2,z+3],'trim')
            for x in (2,12):
                box('End bell',[x,3,z],[x+2,13,z+3],'steel')
        for x in (1,12):
            box('Axle',[x,6,8],[x+3,10,11],'accent')
        if style=='coil':
            for z in (8,10):
                for y in (2,12):
                    box('Winding',[4,y,z],[12,y+2,z+1],'accent')
        if style=='cradle':
            for x in (1,13):
                box('Load shoe',[x,1,5],[x+2,3,14],'accent')
    elif style in ('tube','vessel','valve','radiator'):
        box('Manifold',[5,3,5],[11,13,14],'steel')
        for x in (2,11):
            box('Sight glass',[x,4,7],[x+3,12,11],'accent')
            for y in (2,12):
                box('Gland',[x,y,6],[x+3,y+2,12],'trim')
        for z in ((5,8,11,13) if style=='radiator' else (5,13)):
            for y in (1,13):
                box('Fin',[5,y,z],[11,y+2,z+1],'body')
    elif style in ('rack','rail','cabinet','piston'):
        box('Cassette',[3,3,5],[13,13,14],'body')
        for x in (1,13):
            for y in ((3,6,9,12) if style=='rack' else (3,11)):
                box('Guide rail',[x,y,5],[x+2,y+1,14],'trim',up='accent')
            if style=='piston':
                box('Ram',[x,5,7],[x+2,10,11],'steel')
        for y in (1,13):
            box('Rail cover',[2,y,5],[14,y+2,7],'accent')
    else:
        box('Relay',[3,3,5],[13,13,14],'body')
        for x in (1,13):
            for z in ((5,8,11) if style=='trip' else (5,12)):
                box('Retaining clamp',[x,2,z],[x+2,14,z+2],'trim' if style=='arch' else 'steel')
        for y in (1,13):
            box('Terminal strip',[4,y,6],[12,y+2,13],'accent' if style=='beacon' else 'vent')


def box_writer(elements):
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

    return box


def belt_saddle():
    """A transverse sensor under a bare Create middle span. Leave cargo above y=13 clear."""
    elements = []
    box = box_writer(elements)
    # Native belt surfaces occupy y=3..13 and z=17..31. The optical heads
    # meet the selvage on both sides without crossing either moving belt.
    for x in (5, 9):
        box('Underbelt bow', [x, 1, 16], [x + 2, 2, 32], 'body')
        for z in (16, 31):
            box('Fork upright', [x, 2, z], [x + 2, 10, z + 1], 'steel')
    for z in (16, 31):
        box('Brass sensor head', [5, 10, z], [11, 13, z + 1], 'trim')
        box('Bearing seat', [7, 4, z], [9, 10, z + 1], 'body')
    return cull_interior(elements)


def collar(pipe, vertical):
    """A two-piece bearing in the neighbouring block around an undisturbed native line."""
    elements = []
    box = box_writer(elements)

    def rail(name, x, y, z, w, h, d, tile):
        if vertical:
            x, y, w, h = y, x, h, w
        box(name, [x,y,z], [x+w,y+h,z+d], tile)

    # A 6px square shaft rotating about its centre needs >8.48px clearance.
    # The saddle stops at the tangent, leaving both axial openings unobstructed.
    rim = 'trim' if pipe else 'body'
    thickness = 3 if pipe else 2
    rail('Sensor neck',5,5,16,6,6,1,'body')
    rail('Outer shoe',5,3,17,6,10,thickness,rim)
    rail('Inner shoe',5,3,31-thickness,6,10,thickness,rim)
    if pipe:
        for y in (3,12):
            rail('Compression pad',6,y,20,4,1,8,'body')
    for y in (1,13):
        rail('Split hoop',6,y,18,4,2,12,'body' if pipe else 'trim')
        for z in (18,28):
            for x in (5,10):
                rail('Lock nut',x,y,z,1,2,2,'steel')
    return cull_interior(elements)


def housing(name, base, family):
    elements = []
    box = box_writer(elements)
    icon = symbol(name)
    inline = base and name.endswith('_flow_meter')
    if inline:
        box('Outfeed flange',[1,1,0],[15,15,2],'trim',north='send')
        box('Intake flange',[1,1,14],[15,15,16],'steel',south='receive')
        box('Meter chamber',[2,2,2],[14,14,14],'body',up='symbol')
        for x in (1,14):
            box('Rate display',[x,3,3],[x+1,13,13],'vent')
            for y in (2,13):
                if name == 'fluid_flow_meter':
                    box('Sight glass',[x,y,4],[x+1,y+1,12],'accent')
                elif name == 'energy_flow_meter':
                    for z in (5,7,9):
                        box('Bus bar',[x,y,z],[x+1,y+1,z+1],'accent')
                else:
                    for z in (3,11):
                        box('Retaining band',[x,y,z],[x+1,y+1,z+2],'trim')
        if name == 'item_flow_meter':
            for y in (1,14):
                box('Feed guide',[2,y,2],[14,y+1,14],'accent',up='symbol')
        return elements
    front(box, family, name)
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
    if not base:
        if name in MEK_RIMS:
            mek_mechanism(box, name)
        elif name in STORAGE_PROFILES:
            storage_mechanism(box, name)
        else:
            mechanism(box, name)
        box('Mounting plate',[2,2,14],[14,14,16],'steel',south='symbol')
        return elements
    box('Movement',[3,3,5],[13,13,14],'body')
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
            box('Board',[2,y,6],[14,y+2,13],'iron')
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
        if base and item.stem == 'gauge_configurator':
            continue
        state = assets/'blockstates'/item.name
        name = state.stem
        roles = dict(paint='iron' if base else 'enamel', hot='alert', particle=body, body=body, trim=trim, face=face, lamp='ready',
                     steel='steel', iron='iron', vent='vent', symbol=symbol(name),
                     send='send', receive='receive', ivory='ivory')
        family = namespace.removeprefix('machinometry_')
        roles['accent'] = accent(name, family)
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
        for direction,x,y in DIRECTIONS:
            for on in ([False] if base else [False,True]):
                key='facing='+direction+('' if base else ',powered='+str(on).lower())
                variants[key]=dict(model=prefix+name+('_alarm' if on else ''),x=x,y=y)
        # The Create adapter owns the extra neighbour-dependent collar states.
        if namespace not in ('machinometry_create', 'machinometry_mekanism') or not state.exists() or 'multipart' not in json.loads(state.read_text()):
            write(state,dict(variants=variants))
    if namespace == 'machinometry_create':
        write(assets/'models/block/belt_saddle.json', dict(parent='minecraft:block/block',
              textures={key:prefix+'workshop/'+value for key,value in
                        dict(body='andesite', trim='gilt', steel='iron', particle='andesite').items()},
              elements=belt_saddle()))
        for pipe in (False, True):
            casting = 'copper' if pipe else 'andesite'
            used.update([casting, 'gilt', 'iron'])
            for vertical in (False, True):
                file = ('pipe' if pipe else 'shaft') + '_clamp' + ('_vertical' if vertical else '') + '.json'
                write(assets/'models/block'/file, dict(parent='minecraft:block/block',
                      textures={key:prefix+'workshop/'+value for key,value in
                                dict(body=casting, trim='gilt', steel='iron', particle=casting).items()},
                      elements=collar(pipe, vertical)))
    folder=textures/'workshop'
    folder.mkdir(exist_ok=True)
    subprocess.run(['java', str(TILES.parent/'PackBadges.java'), str(TILES), str(folder),
                    *sorted(used.intersection(EMBLEMS))], check=True)
    for tile in sorted(used):
        if tile in EMBLEMS:
            continue
        if tile == face:
            subprocess.run(['java', str(TILES.parent/'PackScale.java'), str(TILES), face,
                            'iron' if base else {'create':'ivory', 'mekanism':'lime',
                            'ae2':'quartz', 'refined_storage':'azure'}[family], 'iron' if base else 'alert',
                            str(folder/(tile+'.png')), *[str(n) for xy in MARKS for n in xy]], check=True)
        else:
            shutil.copyfile(TILES/(tile+'.png'),folder/(tile+'.png'))
    if not base:
        subprocess.run(['java', str(TILES.parent/'PackScale.java'), str(TILES), face,
                        '--materials', str(folder), *sorted(used.difference(EMBLEMS, {face}))], check=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repositories', nargs='+', type=Path)
    for repository in parser.parse_args().repositories:
        compile_mod(repository)
