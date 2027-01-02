"""Check the native guide routes against each assembled JAR's instrument blockstates and recipes."""
from pathlib import Path
from zipfile import ZipFile
import json, re, sys

def verify(path):
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        mod = next(x.split('/')[1] for x in names if x.endswith('/lang/en_us.json') and x.startswith('assets/machinometry'))
        prefix = 'assets/' + mod + '/'
        recipes = {Path(f).stem for f in names if re.fullmatch(r'data/'+mod+r'/recipes?/[^/]+\.json', f)}
        items = {Path(f).stem for f in names if re.fullmatch(prefix+r'blockstates/[^/]+\.json', f)}
        assert items and items <= recipes, (path, items-recipes)
        labels = json.loads(jar.read(prefix+'lang/en_us.json'))
        pages = [f for f in names if f.startswith(prefix+'guides/machinometry/workshop/') and f.endswith('.md')]
        if mod in ('machinometry_create', 'machinometry_ae2'):
            assert not pages, path
            if mod.endswith('create'):
                assert any(f.endswith('/create/Scenes.class') for f in names), path
                for key in items:
                    for suffix in ('header', 'text_1', 'text_2'):
                        assert labels[f'{mod}.ponder.{key}.{suffix}'].strip(), (path, key)
            elif '1.16.5' not in path.name:
                articles = [jar.read(f).decode() for f in names if '/ae2guide/' in f and f.endswith('.md')]
                routed = [key for text in articles for key in re.findall(r'^\s*- machinometry_ae2:(\w+)\s*$',text,re.M)]
                assert sorted(routed) == sorted(items), (path, items-set(routed))
            return
        for key in items:
            for suffix in ['header','text_1','text_2']:
                assert labels[f'machinometry.ponder.{mod}_{key}.{suffix}'].strip(), key
        if mod != 'machinometry' and ('fabric-' in path.name or '1.16.5' in path.name):
            return
        if mod == 'machinometry':
            assert prefix+'guideme_guides/workshop.json' in names
        assert {Path(f).stem for f in pages} == items | {'index'}, path
        routes = [item for page in pages for item in re.findall(
            r'^\s*- (\w+:\w+)\s*$', jar.read(page).decode(), re.M)]
        assert sorted(routes) == sorted(f'{mod}:{key}' for key in items), (path, routes)
        for page in pages:
            key = Path(page).stem
            if key != 'index':
                text = jar.read(page).decode().replace("\r\n", "\n")
                assert f'item_ids:\n  - {mod}:{key}\n' in text, page
                recipe, = (f for f in names if f in (f'data/{mod}/recipe/{key}.json', f'data/{mod}/recipes/{key}.json'))
                result = json.loads(jar.read(recipe))['result']
                housing = result.get('id') or result['item']
                assert f'<Recipe id="{housing}"' in text, page
                assert labels[f'machinometry.ponder.{mod}_{key}.text_1'] in text, page
                assert labels[f'machinometry.ponder.{mod}_{key}.text_2'].replace('100 percent', '100%') in text, page

for arg in sys.argv[1:]:
    if '1.12.2' in arg: continue
    verify(Path(arg))
    print('OK',Path(arg).name)
