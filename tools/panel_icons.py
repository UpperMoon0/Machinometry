"""Export the panel SVGs from the repository root with resvg-py 0.6.0."""
from pathlib import Path
import resvg_py

output = Path("shared/resources/assets/machinometry/textures/gui/panel")
output.mkdir(parents=True, exist_ok=True)
for source in sorted(Path("artwork/panel").glob("*.svg")):
    for prefix, color in [("", "#8cebd6"), ("light_", "#224b99")]:
        if source.stem == "sun":
            color = "#ffd274"
        texture = output / (prefix + source.stem + ".png")
        svg = source.read_text().replace("currentColor", color)
        texture.write_bytes(resvg_py.svg_to_bytes(svg_string=svg))
        texture.with_suffix(".png.mcmeta").write_text('{"texture":{"blur":true,"clamp":true}}\n')
