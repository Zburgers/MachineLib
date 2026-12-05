# MachineLib 0.7.1+26.2

This is the Fabric 26.2 port of Team Galacticraft's MachineLib 0.7.1. The mod ID and resource namespace are `machinelib`. MachineLib provides APIs, textures, and UI helpers for other mods. The generator, melter, mixer, and batteries are development fixtures in the separate `machinelib_testmod` and are excluded from the runtime jar.

## Runtime and Maven

| Component | Version |
| --- | --- |
| Minecraft | 26.2 |
| Java | 25 |
| Fabric Loader | 0.19.3 |
| Fabric API | `fabric-api-0.156.0+26.2.jar` |
| MachineLib | `machinelib-0.7.1+26.2.jar` |
| Team Reborn Energy | 5.0.0, nested in MachineLib |

The Maven coordinates are `dev.galacticraft:machinelib:0.7.1+26.2`. Run `./gradlew publishToMavenLocal` to install the runtime, sources, Javadoc, and POM under `~/.m2/repository/dev/galacticraft/machinelib/0.7.1+26.2/`.

Use these dependencies in a consumer using non-remapping Fabric Loom:

```groovy
repositories {
    mavenLocal()
    maven { url = 'https://maven.fabricmc.net/' }
}

dependencies {
    implementation 'dev.galacticraft:machinelib:0.7.1+26.2'
    // Include this line when distributing MachineLib inside the consuming mod.
    include 'dev.galacticraft:machinelib:0.7.1+26.2'
}
```

Use a regular external runtime dependency in Fabric metadata when distributing MachineLib as a separate jar.

## Features and verification

| Feature | 26.2 implementation | Coverage |
| --- | --- | --- |
| Energy, item and fluid storage, filters, transfer limits, rollback, and battery charging | Fabric Transfer storage and transactions plus Team Reborn Energy. Variant adapters use the component patch. | Existing JUnit suites, `generator.draintoitem`, `melterTransfersAndPersists`, `mixerTransfersAndProcesses` |
| Slot contents, I/O options, redstone, access levels, and processing state | Value I/O around the existing MachineLib NBT format. Storage codecs retain registry context for component patches. | Security and deserialization unit tests, `generator.loadwithoutlevel`, `melterTransfersAndPersists`, `registryBackedComponentsPersist`, and the mixer world reopen |
| Machine ticking and vanilla recipe helpers | 26.2 server recipe access and assembly. The generator queries the level's fuel values. | `generator.place`, `generator.generatepower`, `vanillaCraftingFromMachineSlots`, melter and mixer processing |
| Extended menus, item slots, tank clicks, and state synchronization | Fabric Menu API with the opening BlockPos. Fabric payload registration and the original machine delta sync. | `MachineClientTests` opens all three menus through block use, shift-clicks items into machines, uses buckets on the mixer tank widgets, changes redstone, siding, and access, then opens the saved mixer |
| Machine block and item models, configured faces, screen panels, and fluid/energy gauges | Custom block state and item model types using 26.2's separate render systems. Screen and layers use GUI extraction. | `runDatagen` and client screenshots listed below |
| Reusable GameTest helpers | MachineLib test descriptions register functions in Minecraft's test registries. Their test instances are added after all dynamic registries load, just before they freeze. Fabric's annotation is available for new standalone tests. | The existing generator suite plus standalone processing tests |
| Config file and optional integrations | MachineLib retains its JSON config. Optional integrations build against their 26.2 APIs. | Existing `MachineLibConfigTest`. Integration entrypoints were compiled and audited. Their optional runtime paths have no in-game coverage in this port. |

## API changes for consumers

- Update parameters, results, codec type arguments, and fields using Mojang `ResourceLocation` to `net.minecraft.resources.Identifier`. This affects `SimpleMachineBlock`, `SecuritySettings` additional access levels, `ItemResourceSlot.recipeCrafted` and `takeRecipes`, `ItemResourceSlot.Spec.icon`, `ItemSlotDisplay.create` and `icon`, `MachineScreen` texture IDs, `MachineModelGenerator`, and the `TextureProvider` builders. Vanilla recipe holders now return a `ResourceKey<Recipe<?>>` from `id()`. Pass `recipe.id().identifier()` to MachineLib's item-slot recipe tracking. Vanilla recipe implementations now use `assemble(input)`.
- Block-entity persistence overrides on `ConfiguredBlockEntity`, `MachineBlockEntity`, and `RecipeMachineBlockEntity` now use `saveAdditional(ValueOutput)` and `loadAdditional(ValueInput)`. `populateUpdateTag(CompoundTag)` and the original `Serializable.createTag()` and `readTag(tag)` remain available. `Serializable` adds default overloads accepting `DynamicOps<Tag>` for custom serializables containing registry-backed components.
- `MachineBlock.neighborChanged` takes the nullable vanilla `Orientation` in place of the source position. Its vanilla `getCloneItemStack` override gains `boolean includeData`. Its existing `appendHoverText(ItemStack, TooltipContext, List<Component>, TooltipFlag)` hook now runs from the MachineLib client item-tooltip callback. The core block classes are server-safe.
- `BaseBlockEntity` now implements Fabric `ExtendedMenuProvider<BlockPos>`. `SynchronizedMenuType` now extends `ExtendedMenuType<Menu, BlockPos>`. The `create` overload accepting the Fabric factory uses `ExtendedMenuType.ExtendedFactory`. Switch the Fabric imports to `net.fabricmc.fabric.api.menu.v1`.
- `MachineItemStorage` still implements `Iterable<ItemResourceSlot>`. Vanilla `Container` now extends `Iterable<ItemStack>`, so pass `storage.asContainer()` to a vanilla container API. `getItem(int)` and `getContainerSize()` remain available directly. Slot icon pairs retain their shape. Supply a GUI sprite as the second identifier, since vanilla now resolves slot icons through the GUI atlas.
- `Tank` adds a default `getTooltip(boolean detailed)` overload. The client supplies the Shift state to retain detailed droplet counts. **Behaviour change:** the no-argument `getTooltip()` is now always non-detailed. Upstream checked `Screen.hasShiftDown()` itself, which common code cannot do. Callers that want the Shift behaviour must pass `Minecraft.getInstance().hasShiftDown()` themselves.
- MachineLib no longer depends on **Bad Packets**. Its payloads go straight through Fabric networking (`PayloadTypeRegistry`, `ServerPlayNetworking`/`ClientPlayNetworking`). Consumers that used Bad Packets classes transitively through MachineLib must depend on it directly or move to Fabric networking. All `GraphicsUtil` drawing methods now take `GuiGraphicsExtractor`.
- `MachineScreen` drawing helpers and hooks take `GuiGraphicsExtractor`. This includes `drawConfigurationPanels`, `drawTitle`, `drawButton`, `drawConfigurationPanelTooltips`, `renderFaceTooltip`, `renderForeground`, `drawCapacitor`, `renderMachineBackground`, and `drawTanks`. Vanilla hooks are now `extractRenderState`, `extractBackground`, `extractLabels`, and `extractTooltip`. Override `mouseClicked(MouseButtonEvent, boolean)` for custom mouse input.
- `MachineTextureBase` and `TextureProvider` accept 26.2's `net.minecraft.client.resources.model.sprite.Material`. Construct it from the sprite identifier. `MachineTextureBase` is still a model descriptor and implements the 26.2 `UnbakedModel` interface. The older `getDependencies`, `resolveParents`, and `bake` methods from that interface are gone. Older machine model JSON can still use texture identifier strings or an object with a `texture` field. Explicit legacy atlas overrides use the 26.2 material baker's atlas selection.
- `MachineModelGenerator` retains its package, with `BlockModelGenerators` imported from `net.minecraft.client.data.models`. `createTrivialMachine` generates both the blockstate and the item definition. For stateful machines, call the new `generateMachineDefinition(gen, block, variants, itemModel)` after generating the corresponding machine texture descriptors. Handwritten blockstate variants need `"fabric:type": "machinelib:machine"` and a `"model"` identifier. Handwritten `assets/<modid>/items/<item>.json` definitions use `{"model":{"type":"machinelib:machine","model":"<modid>:machine/<model>"}}`. The legacy descriptor files under `models/machine/` retain their names and keys.
- `SimpleGameTest` no longer implements Fabric's old `FabricGameTest` and no longer has `invokeTestMethod`. Register `SimpleGameTest`, `MachineGameTest`, and `RecipeGameTest` subclasses under `machinelib-gametest` in the test mod metadata. Their `registerTests` methods, `SimpleGameTest.createTest` overloads, and `MachineGameTest.create*Test` convenience methods use `MachineTestDefinition` in place of vanilla's removed `TestFunction`. The `BasicTest`, `MachineTest`, and `TestSuite` annotation signatures remain available. Batch and group identify tests by name. Minecraft 26.2 groups their execution by test environment.

## Behaviour fixes relative to 1.21.1

These are deliberate corrections found while porting. Downstream code should not rely on the old behaviour.

- Tank clicks send `tank.getId()`, the tank's position in the menu list, instead of `getIndex()`. The old value targeted the wrong tank in menus whose tanks are not in storage order.
- `TankInteractionPayload` rejects negative tank indices.
- `ConfiguredMenu` now syncs redstone mode on the server side.
- The recipe list loads correctly.
- `MachineGameTest.createDrainFluidIntoItemTest` asserts that the tank is empty. Upstream checked `energyStorage().isFull()` by mistake.
- `getCapacityFor` is capped at the slot's capacity.
- `ConfiguredBlockEntity.loadAdditional` calls `updateActiveState` only when the active state actually changed.
- Machine block models report their real material flags (translucent/animated, derived from their sprites) instead of always claiming both. Opaque machines therefore take vanilla's opaque path for outlines, block displays and moving blocks.
- Machine item models cache their configured quads per IO configuration instead of rebuilding them every frame.
- The owner-face fallback in the machine screen uses the owner's default skin, not the viewer's.
- Test instances for `machinelib-gametest` tests are registered from a mixin at the end of dynamic registry loading, the same point Fabric's own GameTest API uses. The earlier port added them from a test-environment registry callback. Minecraft 26.2 loads registries in parallel, so that callback wrote into the test-instance registry while another thread was filling it and could fail world loading with a `ConcurrentModificationException`. Like Fabric's hook, it only runs for the server's load from data packs, not for the client's load of registries synced from the server, which already contain the instances. Registration only runs in development or with `-Dfabric-api.gametest`.
- Machine item tooltips show the owner's name, or "Unknown" while it resolves, never the raw UUID unless Ctrl is held. `MachineClientTests` picks the generator with data and checks the "Owner" and "Access: Private" lines.

## Deviations and limits

- EMI was removed because there is no 26.2 build. REI 26.2.820 with Architectury 21.0.2, JEI 30.48.0.244, WTHIT fabric-20.0.1, Mod Menu 20.0.3, and Cloth Config 26.2.155 are compile-only. WTHIT users still need its Bad Packets dependency. MachineLib sends its own payloads directly through Fabric.
- Machine item tooltips resolve the owner name asynchronously, as upstream did. They show "Unknown" until the profile lookup finishes, and add the UUID while Ctrl is held. Common code installs the resolver through the internal `MachineOwnerTooltip`, and the client replaces it. The statistics panel and WTHIT resolve the name the same way. The persistence tests cover 26.2 round trips. Loading a 1.21.1 world and integrating Galacticraft are unverified.
- The old Mojarn, Git-derived build suffix, Spotless CI step, and upstream GitHub Packages publishing were retired from the port build. The source headers and bundled MIT license remain. CI now builds the port with JDK 25 and the project wrapper. The local publication uses the upstream Maven group and artifact ID.
- The test mod uses existing vanilla textures for batteries and reuses the test mod's item I/O texture for its `ANY` faces. The former generated test assets referenced three texture files absent upstream.
- The client was exercised under Xvfb with an offline Fabric GameTest player. The Prism installation, online profile lookup, and third-party item-model overrides remain unverified.

## Build and test commands

```sh
export JAVA_HOME=/home/naki/.local/opt/android-studio/jbr
flock /tmp/mcmods-game.lock ./gradlew clean build --console plain
flock /tmp/mcmods-game.lock ./gradlew runGameTest --console plain
flock /tmp/mcmods-game.lock ./gradlew runServer --console plain
ALSOFT_DRIVERS=null flock /tmp/mcmods-game.lock xvfb-run -a ./gradlew runDatagen --console plain
ALSOFT_DRIVERS=null flock /tmp/mcmods-game.lock xvfb-run -a ./gradlew runClientGameTest --console plain
./gradlew publishToMavenLocal --console plain
```

On this workstation the cached asset index had the same numeric ID as 26.2 but different contents. Client verification used Mojang's SHA-1-verified 26.2 index and reused the shared asset objects. The local run added the three missing pack metadata and bundled resource-pack objects to an ignored project-local asset directory. The test used the existing shared Minecraft installation.

Loom writes the server report to `build/test-results/gametest.xml` and client screenshots to `build/run/clientGameTest/screenshots/`. The verified screenshots were retained under `run/screenshots/`.

| Screenshot | What to look for |
| --- | --- |
| `0000_machines-placed.png` | Melter, generator, and mixer models in the world and the mixer item in the hotbar |
| `0001_generator-energy-redstone-panel.png` | Generator energy gauge and the three redstone settings |
| `0002_generator-side-and-security-panels.png` | Rendered machine faces, configured side, and private access panel |
| `0003_melter-lava.png` | Powered melter and produced lava in its output tank |
| `0004_mixer-obsidian-and-tanks.png` | Batteries, bucket remainders, energy, water and lava tanks, and obsidian output |
| `0005_mixer-restored.png` | Mixer contents retained after closing and reopening the world |
