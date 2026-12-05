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

import dev.galacticraft.machinelib.api.compat.vanilla.RecipeHelper;
import dev.galacticraft.machinelib.api.machine.configuration.RedstoneMode;
import dev.galacticraft.machinelib.api.storage.slot.ItemResourceSlot;
import dev.galacticraft.machinelib.api.transfer.ResourceFlow;
import dev.galacticraft.machinelib.api.transfer.ResourceType;
import dev.galacticraft.machinelib.api.transfer.TransferType;
import dev.galacticraft.machinelib.api.util.BlockFace;
import dev.galacticraft.machinelib.testmod.block.TestModBlocks;
import dev.galacticraft.machinelib.testmod.block.entity.MelterBlockEntity;
import dev.galacticraft.machinelib.testmod.block.entity.MixerBlockEntity;
import dev.galacticraft.machinelib.testmod.item.TestModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import team.reborn.energy.api.EnergyStorage;

public final class ProcessingTests {
    private static final BlockPos POS = new BlockPos(2, 1, 2);

    @GameTest(maxTicks = 260)
    public void melterTransfersAndPersists(GameTestHelper helper) {
        helper.setBlock(POS, TestModBlocks.MELTER);
        var machine = helper.getBlockEntity(POS, MelterBlockEntity.class);
        machine.getIOConfig().get(BlockFace.TOP).setOption(ResourceType.ENERGY, ResourceFlow.INPUT);
        machine.getIOConfig().get(BlockFace.BOTTOM).setOption(ResourceType.ITEM, ResourceFlow.INPUT);
        var level = helper.getLevel();
        var pos = helper.absolutePos(POS);
        var energy = EnergyStorage.SIDED.find(level, pos, Direction.UP);
        var items = ItemStorage.SIDED.find(level, pos, Direction.DOWN);
        helper.assertTrue(energy != null && energy.supportsInsertion(), "Top should expose an energy input");
        helper.assertTrue(items != null && items.supportsInsertion(), "Bottom should expose an item input");
        try (var transaction = Transaction.openOuter()) {
            helper.assertTrue(energy.insert(MelterBlockEntity.ENERGY_USAGE, transaction) == MelterBlockEntity.ENERGY_USAGE,
                    "Sided energy accepted an unexpected amount");
        }
        helper.assertTrue(machine.energyStorage().isEmpty(), "Aborted energy transfer was retained");
        try (var transaction = Transaction.openOuter()) {
            helper.assertTrue(energy.insert(MelterBlockEntity.ENERGY_USAGE, transaction) == MelterBlockEntity.ENERGY_USAGE,
                    "Sided energy insert failed");
            helper.assertTrue(items.insert(ItemVariant.of(Items.COBBLESTONE), 1, transaction) == 1,
                    "Sided cobblestone insert failed");
            transaction.commit();
        }
        machine.itemStorage().slot(MelterBlockEntity.BATTERY_SLOT).set(TestModItems.INFINITE_BATTERY, 1);
        helper.succeedWhen(() -> {
            helper.assertTrue(machine.fluidStorage().slot(MelterBlockEntity.LAVA_TANK).getAmount()
                    == MelterBlockEntity.GENERATION_RATE, "Melter has not produced lava");
            var registries = level.registryAccess();
            var persisted = BlockEntity.loadStatic(pos, machine.getBlockState(), machine.saveWithFullMetadata(registries), registries);
            helper.assertTrue(persisted instanceof MelterBlockEntity restored
                    && restored.fluidStorage().slot(MelterBlockEntity.LAVA_TANK).getResource() == Fluids.LAVA
                    && restored.fluidStorage().slot(MelterBlockEntity.LAVA_TANK).getAmount() == MelterBlockEntity.GENERATION_RATE
                    && restored.energyStorage().getAmount() == machine.energyStorage().getAmount()
                    && restored.getIOConfig().get(BlockFace.TOP).getType() == ResourceType.ENERGY
                    && restored.getRedstoneMode() == RedstoneMode.IGNORE, "Saved machine state did not round trip");
        });
    }

    @GameTest(maxTicks = 350)
    public void mixerTransfersAndProcesses(GameTestHelper helper) {
        helper.setBlock(POS, TestModBlocks.MIXER);
        var machine = helper.getBlockEntity(POS, MixerBlockEntity.class);
        machine.getIOConfig().get(BlockFace.TOP).setOption(ResourceType.FLUID, ResourceFlow.INPUT);
        var fluid = FluidStorage.SIDED.find(helper.getLevel(), helper.absolutePos(POS), Direction.UP);
        helper.assertTrue(fluid != null && fluid.supportsInsertion(), "Top should expose a fluid input");
        try (var transaction = Transaction.openOuter()) {
            helper.assertTrue(fluid.insert(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET, transaction) == FluidConstants.BUCKET,
                    "Sided water insert failed");
            helper.assertTrue(fluid.insert(FluidVariant.of(Fluids.LAVA), FluidConstants.BUCKET, transaction) == FluidConstants.BUCKET,
                    "Sided lava insert failed");
            transaction.commit();
        }
        machine.energyStorage().setEnergy(machine.energyStorage().getCapacity());
        helper.succeedWhen(() -> {
            helper.assertTrue(machine.itemStorage().getItem(MixerBlockEntity.OUTPUT_SLOT).is(Items.OBSIDIAN),
                    "Mixer has not produced obsidian");
            helper.assertTrue(machine.fluidStorage().slot(MixerBlockEntity.WATER_TANK).getAmount() == FluidConstants.BUCKET / 2,
                    "Mixer consumed the wrong amount of water");
            helper.assertTrue(machine.fluidStorage().slot(MixerBlockEntity.LAVA_TANK).getAmount() == FluidConstants.BUCKET / 2,
                    "Mixer consumed the wrong amount of lava");
        });
    }

    @GameTest
    public void registryBackedComponentsPersist(GameTestHelper helper) {
        helper.setBlock(POS, TestModBlocks.MIXER);
        var machine = helper.getBlockEntity(POS, MixerBlockEntity.class);
        var registries = helper.getLevel().registryAccess();
        var enchantment = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(enchantment, 2);
        var components = DataComponentPatch.builder().set(DataComponents.ENCHANTMENTS, enchantments.toImmutable()).build();
        machine.itemStorage().slot(MixerBlockEntity.OUTPUT_SLOT).set(Items.DIAMOND_SWORD, components, 1);
        var saved = machine.saveWithFullMetadata(registries);
        var loaded = BlockEntity.loadStatic(machine.getBlockPos(), machine.getBlockState(), saved, registries);
        helper.assertTrue(loaded instanceof MixerBlockEntity restored
                && restored.itemStorage().slot(MixerBlockEntity.OUTPUT_SLOT).getResource() == Items.DIAMOND_SWORD
                && restored.itemStorage().slot(MixerBlockEntity.OUTPUT_SLOT).getComponents().equals(components),
                "Registry-backed item component was lost on save and reload");
        helper.succeed();
    }

    @GameTest
    public void vanillaCraftingFromMachineSlots(GameTestHelper helper) {
        var slot = ItemResourceSlot.builder(TransferType.INPUT).create();
        slot.set(Items.OAK_LOG, 1);
        var input = RecipeHelper.craftingInput(1, 1, slot);
        var level = helper.getLevel();
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input);
        helper.assertTrue(result.is(Items.OAK_PLANKS) && result.getCount() == 4,
                "Vanilla crafting did not assemble four planks from the machine slot");
        helper.succeed();
    }
}
