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


# Ponder calculates its bounds from placed blocks. Include the working row at
# Y=1 so setBlock can replace the hidden sockets before each reveal.
blocks = [block(x, 0, z, 0) for x in range(5) for z in range(5)]
blocks.extend(block(2, 1, z, 1) for z in (1, 2, 3))
palette = [tag(8, "Name", string("minecraft:" + name)) + b"\0"
           for name in ("polished_andesite", "smooth_stone")]
structure = (xyz("size", 5, 2, 5) + sequence("palette", 10, palette)
             + sequence("blocks", 10, blocks) + sequence("entities", 10, [])
             + tag(3, "DataVersion", pack(">i", 2586)) + b"\0")
output = Path(__file__).parent / "resources/assets/machinometry/ponder/workshop.nbt"
output.parent.mkdir(parents=True, exist_ok=True)
output.write_bytes(gzip.compress(tag(10, "", structure), mtime=0))
