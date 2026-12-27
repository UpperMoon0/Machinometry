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
