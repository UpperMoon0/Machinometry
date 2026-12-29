# Workshop guide resources

Run `python tools/guides/generate.py` from this checkout alongside Machinometry-Mekanism and Machinometry-Refined-Storage. Regenerate each add-on’s language file first. Check in the pages with each project so builds remain independent. Pass built JAR paths to `python tools/guides/check.py` to compare the item links, recipes and Ponder strings.

The [GuideME resource loader](https://github.com/AppliedEnergistics/GuideME/blob/v21.1.1/src/main/java/guideme/internal/GuideReloadListener.java) collects pages from all namespaces under the same content root. Machinometry declares the book once. Each installed extension can contribute its own index. Forge 20.1.7 and NeoForge 21.1.1 use the same data format, also found in 26.1.17-beta and 26.2.2-alpha. The latter two are preview formats. GuideME is optional for this book.

Create owns its Ponder storyboards. The AE2 chapter already indexes the ME instruments. Keep both namespaces out of the shared Ponder registrar and workshop pages so each item has one route per supported channel.
