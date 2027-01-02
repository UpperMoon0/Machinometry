# Machinometry changelog

## 0.1.2 — Unreleased

Added compass selection on compatible probes, separate alarm settings per reading, clock inspection, optional diagnostic labels and controller-aware tank adapters.

## 0.1.1

- Show the stored amount and unit below the needle on inventory, tank and energy gauges on Minecraft 1.20.1 and newer.
- Shorten large storage readings on all versions, for example 24M FE.
- Distribute this version under GPL-3.0-only.

## 0.1.0

- Measure item, fluid and energy transfers with inline meters. Existing machines drive the transfers.
- Monitor inventories, tanks and stored energy with dedicated gauges.
- Point a passive gauge at a nearby machine with the Gauge Configurator. Copy settings between matching instruments while preserving each destination’s own target.
- Configure redstone thresholds, output sides, pulses and latched signals.
- Build add-ons against the [integration API](docs/integrations.md) using the matching loader and Minecraft version.

See the [installation table](README.md#installation) for loader support and platform differences.
