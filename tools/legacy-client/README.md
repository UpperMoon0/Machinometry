# Forge 1.12.2 client checks

Use a Linux desktop or Xvfb with Java 8, Bash 4.4 or newer and the dependencies
listed in the selected module. Point JAVA_HOME at the Java 8 installation and
set DISPLAY. Install the matching foundation artifact locally or pass the
candidate Maven repository property. Run from the foundation checkout.

```sh
tools/legacy-client/run platforms/forge-1.12.2
tools/legacy-client/run ../Machinometry-AE2/platforms/forge-1.12.2
```

ForgeGradle 3 can install a task action that calls System.exit after the
game exits. Each module disables forceExit so Gradle can report the game exit
correctly. The launcher checks both the build result and the fixture's in-world
success marker. Test worlds remain under the module's build/smoke directory.

## Inspect the dial and settings

The foundation's Forge 1.12.2 and 1.16.5 fixtures also support an optional
visual test. Set `MACHINOMETRY_VISUAL=vanilla` for the chest menu without
OpenUI or `MACHINOMETRY_VISUAL=openui` with the corresponding mapped OpenUI
mod in the client’s `mods` folder. Use a dedicated test directory. An OpenUI
compile-only dependency by itself does not install the mod in the client.
Run the platform’s `-Psmoke runClient` task on a desktop or Xvfb.

After transfer checks, the integrated server places an inventory gauge on a
chest. The client waits for zero, asks the server to fill 18 of 27 stacks,
checks an intermediate needle position and waits for two-thirds full. It
then clicks the block under the crosshair with an empty hand. Require both
the normal transfer marker and `MACHINOMETRY_VISUAL_PASS` with the expected
screen class. Inspect `empty.png`, `filled.png` and `settings.png` in the
client working directory for legibility and clipping. Each run overwrites
these captures.
