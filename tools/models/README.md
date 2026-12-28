# Workshop materials

The 32 original material and emblem tiles in this folder were generated as
two 4×4 ImageGen sheets. Each tile was center-cropped to a 312-pixel square
before CPU inference with PixelArt-Downsampler V6. The selected checkpoint
has SHA-256 `93e0559652d948b833de1735789f4a33e0eeef9997152b51baf5d7379a5f87bc`.
The resulting 16×16 PNGs are the artwork sources for this compiler.
No model weights or third-party mod art are needed to build a mod.

Run from the folder containing all five checkouts. You can also pass one
checkout at a time. Geometry and textures are checked in for each mod.

```sh
python Machinometry/tools/models/housings.py Machinometry Machinometry-Create Machinometry-AE2 Machinometry-Mekanism Machinometry-Refined-Storage
python Machinometry/tools/models/verify.py Machinometry Machinometry-Create Machinometry-AE2 Machinometry-Mekanism Machinometry-Refined-Storage
```

The UV rectangles use a 16-unit texture grid. Narrow bands and small lights
sample subrectangles. The face uses a continuous crop across separate bezel
sections. Each pixel spans exactly one sixteenth of a block.

Regeneration uses the JDK 21 source launcher for PackScale.java. It places the
graduation samples directly in the north-facing dial tile before baking.
The compiler removes faces fully covered by adjoining boxes. The verifier
checks the remaining area of every face and the exact UV span in each state.

## Integration materials

The integration casings use a third ImageGen sheet, split into sixteen
304×304 crops and passed through the same V6 checkpoint. In row order these
are walnut, gilt, andesite, ivory, armor, turquoise, louvers, lime, quartz,
crystal, voidstone, fluix, porcelain, titanium, azure and LCD glass.
PackScale selects samples from these tiles at the original coordinates.
The Create housing steps around a brass ring. Mekanism uses a vented case
with light pipes. AE2 uses paired quartz sockets with a crystal bridge.
Refined Storage uses ceramic panels and stacked rails. Each alarm swaps
only the relay window, keeping the scale and pointer legible.
