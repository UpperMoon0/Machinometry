"""Check the Ponder bridge on packaged foundation and optional add-on jars.

Pass a single platform's JARs in any order. Does not require a running client.
"""
import json
from pathlib import Path
import sys
import subprocess
import tempfile
from zipfile import ZipFile


def check(paths):
    roots = {"machinometry", "machinometry_refined_storage", "machinometry_mekanism"}
    references = (b"net/createmod/ponder/", b"net/createmod/catnip/", b"com/simibubi/create/foundation/ponder/")
    checked = 0
    instruments = []
    foundation = False
    for path in paths:
        with ZipFile(path) as jar:
            entries = set(jar.namelist())
            if "assets/machinometry/lang/en_us.json" in entries:
                foundation = True
                scene = "com/nstut/machinometry/ponder/WorkshopScenes.class"
                assert scene in entries, path
                adapter = jar.read(scene)
                assert any(ref in adapter for ref in references), path
                assert b"setPonderReading" in adapter, path
                legacy = references[2] in adapter
                captions = json.loads(jar.read("assets/machinometry/lang/en_us.json"))
                if not legacy:
                    assert b"Fill" in adapter and b"GaugeLabel" in adapter and b"example_reading" in adapter, path
                    assert "%s" in captions["machinometry.ponder.shared.example_reading"]
                for suffix in ("", "_7", "_9", "_11"):
                    plate = f"assets/machinometry/ponder/workshop{suffix}.nbt"
                    assert jar.read(plate) == (Path(__file__).parent / "resources" / plate).read_bytes(), path
                for name in entries:
                    if name.endswith(".class") and name != scene:
                        code = jar.read(name)
                        assert not any(ref in code for ref in references), (path, name)
            for namespace in roots:
                prefix = f"assets/{namespace}/blockstates/"
                states = [Path(name).stem for name in entries if name.startswith(prefix) and name.endswith(".json")]
                if not states:
                    continue
                language = json.loads(jar.read(f"assets/{namespace}/lang/en_us.json"))
                for item in states:
                    instruments.append(namespace + ":" + item)
                    key = f"machinometry.ponder.{namespace}_{item}"
                    for suffix in (".header", ".text_1", ".text_2"):
                        assert language[key + suffix].strip(), (path, key)
                checked += len(states)
    assert foundation and checked >= 6
    if legacy:
        # Bundled Ponder has no text parameters. Every lesson needs a literal caption.
        for instrument in instruments:
            key = "machinometry.ponder." + instrument.replace(":", "_") + ".text_3"
            assert any(c.isdigit() for c in captions[key]), key
    folder = Path(__file__).parent
    api = folder.parent / "core/src/main/java/com/nstut/machinometry/api"
    with tempfile.TemporaryDirectory() as classes:
        subprocess.run(["javac", "-d", classes, *sorted((folder/"common").rglob("*.java")),
                        api/"Reading.java", api/"Instrument.java", folder/"AssemblyCheck.java"], check=True)
        subprocess.run(["java", "-cp", classes, "com.nstut.machinometry.ponder.AssemblyCheck",
                        *instruments], check=True)
    print(f"Found {checked} translated instrument lessons and an isolated Ponder adapter.")


if __name__ == "__main__":
    check(sys.argv[1:])
