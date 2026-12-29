# Foundation gameplay fixtures

From each Fabric and Forge 1.20.1 or Fabric and NeoForge 1.21.1 platform,
run the platform Gradle wrapper with `-PgameTests runGameTestServer`.
Require both tests to pass in the server log. The flag adds test-only sources
and disallows packaging a mod JAR. Build the release separately without it.

* Six faces observes a barrel from every direction through the public
  computer API. It distinguishes an empty barrel, 57 ingots, removal and a
  replacement barrel at the same position.
* Idle leaves 57 ingots over a downward inline meter for 45 ticks. It checks
  both inventories, the two port directions, the displayed rate and the total.

The 26.x platforms use their own GameTest registration APIs. For older
Forge versions see the [legacy client](../../tools/legacy-client/README.md).
