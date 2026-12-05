/*
 * Copyright (c) 2021-2026 Team Galacticraft
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */


package dev.galacticraft.machinelib.testmod.gametest;

import dev.galacticraft.machinelib.api.block.MachineBlock;
import dev.galacticraft.machinelib.api.machine.configuration.RedstoneMode;
import dev.galacticraft.machinelib.api.machine.configuration.AccessLevel;
import dev.galacticraft.machinelib.api.transfer.ResourceType;
import dev.galacticraft.machinelib.api.util.BlockFace;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import dev.galacticraft.machinelib.api.menu.MachineMenu;
import dev.galacticraft.machinelib.client.api.screen.MachineScreen;
import dev.galacticraft.machinelib.client.impl.model.MachineBakedModel;
import dev.galacticraft.machinelib.testmod.block.TestModBlocks;
import dev.galacticraft.machinelib.testmod.block.entity.MelterBlockEntity;
import dev.galacticraft.machinelib.testmod.block.entity.MixerBlockEntity;
import dev.galacticraft.machinelib.testmod.client.screen.GeneratorScreen;
import dev.galacticraft.machinelib.testmod.client.screen.MelterScreen;
import dev.galacticraft.machinelib.testmod.client.screen.MixerScreen;
import dev.galacticraft.machinelib.testmod.item.TestModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class MachineClientTests implements FabricClientGameTest {
    private static final BlockPos GENERATOR = new BlockPos(0, 100, 0);
    private static final BlockPos MELTER = new BlockPos(-2, 100, 0);
    private static final BlockPos MIXER = new BlockPos(2, 100, 0);

    @Override
    public void runTest(ClientGameTestContext context) {
        TestWorldSave save;
        try (var world = context.worldBuilder().setUseConsistentSettings(true).create()) {
            save = world.getWorldSave();
            var server = world.getServer();
            server.runCommand("fill -5 99 -4 5 99 5 minecraft:stone");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 100 3.5 180 22");
            context.waitFor(client -> client.player != null && client.player.getY() >= 100
                    && client.player.blockPosition().getZ() == 3);
            world.getConnection().waitForChunksRender();

            place(context, world, GENERATOR, TestModItems.GENERATOR, TestModBlocks.GENERATOR);
            place(context, world, MELTER, TestModItems.MELTER, TestModBlocks.MELTER);
            place(context, world, MIXER, TestModItems.MIXER, TestModBlocks.MIXER);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("machines-placed");

            open(context, world, GENERATOR, GeneratorScreen.class);
            quickMove(context, world, 9, new ItemStack(Items.COAL));
            context.waitFor(client -> ((MachineMenu<?>) client.player.containerMenu).energyStorage.getAmount() >= 1000);
            click(context, -10, 12);
            context.takeScreenshot("generator-energy-redstone-panel");
            click(context, -24, 33);
            server.waitFor(s -> ((MachineMenu<?>) s.getPlayerList().getPlayers().getFirst().containerMenu)
                    .be.getRedstoneMode() == RedstoneMode.HIGH);
            click(context, -10, 12);
            click(context, -10, 38);
            click(context, -60, 61);
            server.waitFor(s -> ((MachineMenu<?>) s.getPlayerList().getPlayers().getFirst().containerMenu)
                    .be.getIOConfig().get(BlockFace.TOP).getType() == ResourceType.ENERGY);
            click(context, 182, 38);
            click(context, 250, 63);
            server.waitFor(s -> ((MachineMenu<?>) s.getPlayerList().getPlayers().getFirst().containerMenu)
                    .security.getAccessLevel() == AccessLevel.PRIVATE);
            context.takeScreenshot("generator-side-and-security-panels");
            click(context, 182, 38);
            click(context, -10, 38);
            close(context);
            assertOwnerTooltip(context, server);

            open(context, world, MELTER, MelterScreen.class);
            quickMove(context, world, 9, new ItemStack(TestModItems.INFINITE_BATTERY));
            quickMove(context, world, 10, new ItemStack(Items.COBBLESTONE));
            context.waitFor(client -> ((MachineMenu<?>) client.player.containerMenu).fluidStorage
                    .slot(MelterBlockEntity.LAVA_TANK).getAmount() == MelterBlockEntity.GENERATION_RATE, 360);
            context.takeScreenshot("melter-lava");
            close(context);

            open(context, world, MIXER, MixerScreen.class);
            quickMove(context, world, 9, new ItemStack(TestModItems.INFINITE_BATTERY));
            quickMove(context, world, 10, new ItemStack(Items.WATER_BUCKET));
            quickMove(context, world, 11, new ItemStack(Items.LAVA_BUCKET));
            context.waitFor(client -> ((MachineMenu<?>) client.player.containerMenu).itemStorage
                    .getItem(MixerBlockEntity.OUTPUT_SLOT).is(Items.OBSIDIAN), 420);
            transferFromCursor(context, world, 12, Items.WATER_BUCKET, 52, 40);
            transferFromCursor(context, world, 13, Items.LAVA_BUCKET, 74, 40);
            context.waitFor(client -> ((MachineMenu<?>) client.player.containerMenu).fluidStorage
                    .slot(MixerBlockEntity.LAVA_TANK).getAmount() >= FluidConstants.BUCKET);
            context.takeScreenshot("mixer-obsidian-and-tanks");
            close(context);
        }

        try (var reopened = save.open()) {
            context.waitFor(client -> client.player != null);
            open(context, reopened, MIXER, MixerScreen.class);
            context.waitFor(client -> ((MachineMenu<?>) client.player.containerMenu).itemStorage
                    .getItem(MixerBlockEntity.OUTPUT_SLOT).is(Items.OBSIDIAN));
            context.takeScreenshot("mixer-restored");
            close(context);
            context.runOnClient(client -> client.gameMode.startDestroyBlock(MIXER, Direction.SOUTH));
            reopened.getServer().waitFor(server -> server.overworld().getBlockState(MIXER).isAir());
        }
    }

    // A picked (ctrl+middle-click) machine item carries its security data; its tooltip must name the
    // owner (or say Unknown while the profile lookup is pending) rather than print the raw UUID.
    private static void assertOwnerTooltip(ClientGameTestContext context, TestServerContext server) {
        ItemStack picked = server.computeOnServer(s -> {
            var level = s.overworld();
            var state = level.getBlockState(GENERATOR);
            return ((MachineBlock) state.getBlock()).getCloneItemStack(level, GENERATOR, state, true);
        });
        context.runOnClient(client -> {
            String owner = client.player.getUUID().toString();
            String name = client.player.getGameProfile().name();
            List<String> lines = picked.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL)
                    .stream().map(Component::getString).toList();
            String ownerLine = lines.stream().filter(l -> l.startsWith("Owner: ")).findFirst()
                    .orElseThrow(() -> new AssertionError("No owner line in machine tooltip: " + lines));
            if (ownerLine.contains(owner)) {
                throw new AssertionError("Owner tooltip shows the raw UUID: " + ownerLine);
            }
            if (!ownerLine.equals("Owner: " + name) && !ownerLine.equals("Owner: Unknown")) {
                throw new AssertionError("Unexpected owner tooltip: " + ownerLine + " (player " + name + ")");
            }
            if (lines.stream().noneMatch(l -> l.equals("Access: Private"))) {
                throw new AssertionError("Tooltip lacks the private access level: " + lines);
            }
        });
    }

    private static void place(ClientGameTestContext context, TestSingleplayerContext world,
                              BlockPos pos, Item item, Block block) {
        give(world, 0, new ItemStack(item));
        context.waitFor(client -> client.player.getMainHandItem().is(item));
        context.runOnClient(client -> {
            BlockPos floor = pos.below();
            client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
        });
        world.getServer().waitFor(server -> server.overworld().getBlockState(pos).is(block));
        context.waitFor(client -> client.level.getBlockState(pos).is(block));
        context.runOnClient(client -> {
            var model = client.getModelManager().getBlockStateModelSet().get(client.level.getBlockState(pos));
            if (!(model instanceof MachineBakedModel)
                    || model.particleMaterial().sprite().contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                throw new AssertionError("Missing machine block model at " + pos);
            }
        });
    }

    private static void open(ClientGameTestContext context, TestSingleplayerContext world,
                             BlockPos pos, Class<? extends Screen> screen) {
        give(world, 0, ItemStack.EMPTY);
        context.waitFor(client -> client.level.getBlockState(pos).getBlock() instanceof MachineBlock
                && client.player.getMainHandItem().isEmpty());
        context.runOnClient(client -> client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, 0.5), Direction.SOUTH, pos, false)));
        context.waitForScreen(screen);
    }

    private static void give(TestSingleplayerContext world, int index, ItemStack stack) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().setItem(index, stack);
            player.containerMenu.broadcastChanges();
        });
    }

    private static void quickMove(ClientGameTestContext context, TestSingleplayerContext world,
                                  int inventoryIndex, ItemStack stack) {
        give(world, inventoryIndex, stack);
        context.waitFor(client -> ItemStack.matches(client.player.getInventory().getItem(inventoryIndex), stack));
        context.runOnClient(client -> {
            var player = client.player;
            var menu = player.containerMenu;
            int index = menu.findSlot(player.getInventory(), inventoryIndex).orElseThrow();
            client.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.QUICK_MOVE, player);
        });
        world.getConnection().waitForServerboundPackets();
    }

    private static void transferFromCursor(ClientGameTestContext context, TestSingleplayerContext world,
                                           int inventoryIndex, Item bucket, int tankX, int tankY) {
        give(world, inventoryIndex, new ItemStack(bucket));
        context.waitFor(client -> client.player.getInventory().getItem(inventoryIndex).is(bucket));
        context.runOnClient(client -> {
            var player = client.player;
            var menu = player.containerMenu;
            int index = menu.findSlot(player.getInventory(), inventoryIndex).orElseThrow();
            client.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.PICKUP, player);
        });
        world.getServer().waitFor(server -> server.getPlayerList().getPlayers().getFirst().containerMenu.getCarried().is(bucket));
        click(context, tankX, tankY);
        world.getServer().waitFor(server -> server.getPlayerList().getPlayers().getFirst().containerMenu.getCarried().is(Items.BUCKET));
        context.runOnClient(client -> {
            var player = client.player;
            var menu = player.containerMenu;
            int index = menu.findSlot(player.getInventory(), inventoryIndex).orElseThrow();
            client.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.PICKUP, player);
        });
        world.getConnection().waitForServerboundPackets();
    }

    private static void click(ClientGameTestContext context, int x, int y) {
        context.runOnClient(client -> {
            var screen = (MachineScreen<?, ?>) client.gui.screen();
            if (!screen.mouseClicked(new MouseButtonEvent(screen.getX() + x, screen.getY() + y,
                    new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0)), false)) {
                throw new AssertionError("Machine screen did not handle click at " + x + ", " + y);
            }
        });
    }

    private static void close(ClientGameTestContext context) {
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitForScreen(null);
    }
}
