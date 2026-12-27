# Probe overlays

Jade and WTHIT can show a connected instrument’s synchronized reading on a client. The provider targets the public `ProbeBlock` class, so third-party blocks using that class work without adding another plugin. No server data requests or extra measurement calls are needed. The foundation’s original inline meters are separate block types.

These integrations compile against optional APIs. Neither HUD ships in the Machinometry JAR. Fabric discovers the Jade plugin through the `jade` entrypoint. Forge and NeoForge use Jade’s annotation scanner. WTHIT reads a client-only entry in `wthit_plugins.json`. Both providers consume the value that the world renderer already receives, including the unavailable state.

| Minecraft | Loader | Jade source | WTHIT compile API |
| --- | --- | --- | --- |
| 1.20.1 | Fabric | [11.13.3](https://github.com/Snownee/Jade/tree/fabric-11.13.3) | 8.22.0 |
| 1.20.1 | Forge | [11.13.4](https://github.com/Snownee/Jade/tree/forge-11.13.4) | 8.22.0 |
| 1.21.1 | Fabric | [15.10.6](https://github.com/Snownee/Jade/tree/fabric-15.10.6) | 12.10.2 |
| 1.21.1 | NeoForge | [15.10.6](https://github.com/Snownee/Jade/tree/neoforge-15.10.6) | 12.10.2 |

WTHIT publishes a [loader-neutral Mojang-mapped API](https://maven.bai.lol/mcp/mobius/waila/wthit-api/). Its NeoForge 1.21.1 downloads were tagged beta at inspection. API compilation alone does not confirm a working HUD. Run the platform build to exercise `verifyTooltipIsolation`, then inspect with each HUD installed separately and again with both absent.
