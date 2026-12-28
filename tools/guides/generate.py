"""Build optional GuideME chapters from the same English text as Ponder.
Run beside the Mekanism and Refined Storage checkouts after generating language files.
"""
import json
from pathlib import Path

core = Path(__file__).resolve().parents[2]
base = 'machinometry'
directory = Path('guides/machinometry/workshop')
root = core/'shared/resources/assets'/base
assets = root/directory
definition = root/'guideme_guides/workshop.json'
definition.parent.mkdir(exist_ok=True)
definition.write_text(json.dumps({'item_settings': {'display_name': {'text': 'Machinometry Workshop'}}}, indent=2)+'\n')
basics = {
    'item_flow_meter': ('Aim the front at a chest. A hopper or pipe must push into the rear or pull from the front.', 'Counts accepted items. A rejected stack adds nothing and a partial transfer adds only the accepted amount.'),
    'fluid_flow_meter': ('Aim the front at a tank. Use an external pump to move fluid through the meter.', 'Measures fluid accepted by the destination. Filling the tank from a different pipe bypasses the meter.'),
    'energy_flow_meter': ('Point the front at an energy input. The source or receiver must move the energy.', 'Measures energy delivered through the meter. A charged battery can stop drawing power.'),
    'inventory_gauge': ('Attach to an accessible side of an inventory with the dial facing out.', 'Compares stored items with the capacity of the exposed slots. A comparator follows the fill level.'),
    'tank_gauge': ('Attach the back to an accessible tank face.', 'Compares stored fluid with tank capacity. Fill the tank to raise the needle.'),
    'energy_gauge': ('Place against a battery with the dial facing out.', 'Compares stored energy with capacity. A full battery can show a high reading even when no energy is moving.'),
}
def chapter(ns, title, language, folder, entries, position):
    folder.mkdir(parents=True, exist_ok=True)
    links = []
    for order, name in enumerate(sorted(entries), 1):
        item = f'{ns}:{name}'
        label = language[f'block.{ns}.{name}']
        key = f'machinometry.ponder.{ns}_{name}'
        mount, reading = [language[key+'.text_'+n] for n in '12']
        reading = reading.replace("100 percent", "100%")
        if ns != base:
            action = 'Right-click the dial with an empty hand to open settings. Set the alarm threshold and choose which faces send power. Turn the alarm off to keep only the comparator output.'
        elif name.endswith('_flow_meter'):
            action = 'The meter never starts a transfer or stores resources. Right-click with an empty hand to set a rate alarm. Try stopping the input. The rate falls while the total stays recorded.'
        else:
            action = 'Right-click with an empty hand to set a fill alarm. If the needle is missing, check the storage side configuration and keep the target loaded.'
        links.append(f'- [{label}]({name}.md)')
        (folder/(name+'.md')).write_text(f"""---
navigation:
  title: {json.dumps(label)}
  icon: {item}
  parent: {ns}:index.md
  position: {order}
item_ids:
  - {item}
---

# {label}

<ItemImage id="{item}" scale="2" />

{mount}

{reading}

## Try it

{action}

<Recipe id="{item}" />
""")
    intro = ('Install a flow meter in the line. Mount a storage gauge against the container. Choose an instrument below or browse installed add-ons in the sidebar.' if ns==base else
             'Mount the sensor against the target. A missing needle means no usable reading. Check that the machine is loaded and the connection is valid.')
    (folder/'index.md').write_text(f"""---
navigation:
  title: {title}
  position: {position}
  icon: {ns}:{next(iter(sorted(entries)))}
---

# {title}

{intro}

""" + '\n'.join(links)+'\n')

lang = root/'lang/en_us.json'
labels = json.loads(lang.read_text())
for name, (mount, reading) in basics.items():
    key = f'machinometry.ponder.machinometry_{name}'
    labels.update({key+'.header':labels['block.machinometry.'+name],key+'.text_1':mount,key+'.text_2':reading})
lang.write_text(json.dumps(labels, indent=2, ensure_ascii=False)+'\n')
chapter(base, 'Machinometry', labels, assets, basics, 1)
for repo, ns, title, pos in [('Machinometry-Mekanism','machinometry_mekanism','Mekanism',2),
                             ('Machinometry-Refined-Storage','machinometry_refined_storage','Refined Storage',3)]:
    addon = core.parent/repo
    lang = addon/'shared/src/main/resources/assets'/ns/'lang/en_us.json'
    labels = json.loads(lang.read_text())
    for target in ['forge-1.20.1','neoforge-1.21.1','neoforge-26.1.2']:
        source = addon/'platforms'/target/'src/main/resources'
        if not source.is_dir(): continue
        data = source if pos==2 or target.startswith('forge') else addon/'shared/modern/resources'
        entries = {p.stem for p in (data/'data'/ns).glob('recipe*/*.json')}
        assert entries, source
        chapter(ns,title,labels,source/'assets'/ns/directory,entries,pos)
