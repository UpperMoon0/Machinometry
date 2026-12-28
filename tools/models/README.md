# Workshop materials

The original material tiles and revised metal inlays were generated on
4×4 ImageGen sheets. Each tile was center-cropped to a 312-pixel square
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

## Identification and mounting

The casting table groups instruments by mechanism. A winding, sight glass,
relay, sliding rack or bearing can be seen in profile. Front cutouts, ceramic
keys and coloured inlays distinguish meters on a panel where the backs are
hidden. The verifier compares front surfaces separately from the full model.

Run the Create repository's `tools/mounts.py` to generate the multipart
blockstates. The workshop compiler preserves them and emits both axes of the
shaft bearing and pipe clamp. The pickup sits behind the dial in the same
space as the existing native line. It has no inventory or kinetic connection
of its own. The shaft aperture is ten pixels across to clear the diagonal
of a rotating six-pixel shaft. The pipe pads meet the eight-pixel tube.

## Meter markings

PackBadges.java samples the workshop sheet’s V6 steel, enamel and iron
tiles at native resolution. The bolt, arrows, parcel and droplet have a
ten-pixel relief stencil. Five tones of the V6 enamel define polished edges,
midtones and shaded returns. A one-pixel shadow separates the inlay from
the recessed steel. The other motifs retain the sheet’s interior detail.
A twelve-pixel back plate includes the whole stencil. Keep emblems off
narrow faces and hidden channels. Changing texture filtering on the
Minecraft atlas would also affect neighbouring sprites.

## Colour and readability

Keep high-contrast grain off the dial. The AE2 readout uses LCD glass with
fluix on the rim. PackScale derives the casing colours from the native V6
tile luminance around each material's midtone. This preserves pixel positions
and limits the contrast of large ribs and bands. Each column of FINISH belongs
to one integration. Keep alarm red separate from the unpowered materials.

The fixed tray on each flow meter is the direction reference. Blue enters
the tray and orange leaves it. Keep the same tray when rotating or mounting
the meter vertically. The long-side display shows the direction in the world.

## Dense factory pack

From a directory containing the five repositories, run with Python 3.10+,
Pillow (verification only) and JDK 17 or newer. Set the Minecraft version
to match the client. Pass only the repositories whose gauges you use.

```sh
python3 Machinometry/tools/models/dense.py dense.zip --minecraft 1.21.1 Machinometry Machinometry-Create Machinometry-AE2 Machinometry-Mekanism Machinometry-Refined-Storage
python3 Machinometry/tools/models/verify_dense.py dense.zip Machinometry Machinometry-Create Machinometry-AE2 Machinometry-Mekanism Machinometry-Refined-Storage
```

Put the ZIP in the client resourcepacks folder and enable it above the mod
resources. Disable it when using third-party gauge textures. Each merged
surface uses a baked copy of the original texels. The verifier checks position,
orientation, depth and RGBA at each model pixel in both alarm states. The
three inline meters keep their existing meshes. Server shapes, synchronization
and animated pointers are unchanged. Selecting a pack format alone does
not establish gameplay compatibility.
