#!/usr/bin/env python3
"""Check the instrument contract in built loader JARs, without booting a client."""
import argparse
import json
import re
import subprocess
import zipfile
from pathlib import Path


def check(jar):
    with zipfile.ZipFile(jar) as archive:
        names = archive.namelist()
        table, = (path for path in names if path.endswith('/HousingModels.class'))
        shapes = archive.read(table)
        locale, = (path for path in names if re.fullmatch(r'assets/machinometry[^/]*/lang/en_us\.(lang|json)', path))
        namespace = locale.split('/')[1]
        translations = archive.read(locale).decode('utf8')
        lang = json.loads(translations) if locale.endswith('.json') else dict(
            line.split('=', 1) for line in translations.splitlines() if '=' in line)
        if namespace == 'machinometry':
            assert 'machinometry.configurator.mode.relative' in lang, jar
            assert 'machinometry.configurator.mode.absolute' in lang, jar
            assert 'com/nstut/machinometry/api/MeasurementProfile.class' in names, jar
            assert any(path.endswith('/GaugeConfigurator.class') for path in names), jar
            ids = ('inventory_gauge', 'tank_gauge', 'energy_gauge',
                   'item_flow_meter', 'fluid_flow_meter', 'energy_flow_meter')
        else:
            catalogue, = (path for path in names if path.endswith(('/Gauge.class', '/Dial.class', '/Meter.class')))
            code = archive.read(catalogue)
            assert b'/api/MeasurementProfile' in code and b'/api/Housing' in code, jar
            # Inspect each adapter independently. Legacy catalogues differ from modern ones.
            enum = catalogue[:-6].replace('/', '.')
            fields = subprocess.check_output(['javap', '-p', '-c', '-classpath', str(jar), enum], text=True)
            constants = re.findall(r'public static final ' + re.escape(enum) + r' ([A-Z0-9_]+);', fields)
            # A reference somewhere in the class does not prove that every
            # constant declares its own profile. Check each enum initializer.
            assert '/api/MeasurementProfile.register:' in fields, jar
            init = fields.split('static {};', 1)[1]
            for constant in constants:
                before, marker, init = init.partition('// Field ' + constant + ':')
                assert marker and before.count('/api/MeasurementProfile."<init>":') == 1, (jar, constant)
            ids = [name.lower() for name in constants]
        assert ids, jar
        for name in ids:
            assert (namespace + ':' + name).encode() in shapes, (jar, name)
            if namespace != 'machinometry_mekanism':
                for part in ('mount', 'scope'):
                    key = f'tooltip.{namespace}.{name}.{part}'
                    assert lang.get(key), (jar, key)
        return len(ids)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('jars', type=Path, nargs='+')
    args = parser.parse_args()
    for jar in args.jars:
        print(jar.name, check(jar))
