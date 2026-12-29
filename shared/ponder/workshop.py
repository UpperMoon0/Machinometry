"""Write the Ponder workbench. Uses only vanilla states for optional mod isolation."""
import gzip
from pathlib import Path
from struct import pack


def string(value):
    encoded = value.encode("utf-8")
    return pack(">H", len(encoded)) + encoded


def tag(kind, key, payload):
    return bytes([kind]) + string(key) + payload


def sequence(key, kind, items):
    return tag(9, key, pack(">Bi", kind, len(items)) + b"".join(items))


def xyz(key, x, y, z):
    return sequence(key, 3, [pack(">i", n) for n in (x, y, z)])


def block(x, y, z, index):
    return xyz("pos", x, y, z) + tag(3, "state", pack(">i", index)) + b"\0"


# Hidden marker extends Ponder's computed bounds above the last machine
# layer. No marker lies in a section selected by the storyboard.
for size in (5, 7, 9, 11):
    blocks = [block(x, 0, z, 0) for x in range(size) for z in range(size)]
    blocks.append(block(0, 12, 0, 1))
    palette = [tag(8, "Name", string("minecraft:" + name)) + b"\0"
               for name in ("polished_andesite", "barrier")]
    structure = (xyz("size", size, 13, size) + sequence("palette", 10, palette)
                 + sequence("blocks", 10, blocks) + sequence("entities", 10, [])
                 + tag(3, "DataVersion", pack(">i", 2586)) + b"\0")
    name = "workshop" if size == 5 else f"workshop_{size}"
    output = Path(__file__).parent / f"resources/assets/machinometry/ponder/{name}.nbt"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(gzip.compress(tag(10, "", structure), mtime=0))
