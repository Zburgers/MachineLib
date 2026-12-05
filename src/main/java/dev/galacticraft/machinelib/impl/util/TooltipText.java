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

package dev.galacticraft.machinelib.impl.util;

import dev.galacticraft.machinelib.api.config.Config;
import dev.galacticraft.machinelib.impl.Constant;
import dev.galacticraft.machinelib.impl.MachineLib;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.List;

public final class TooltipText {
    private static final ThreadLocal<NumberFormat> NUMBER_FORMAT = ThreadLocal.withInitial(() -> {
        NumberFormat format = NumberFormat.getNumberInstance();
        format.setRoundingMode(RoundingMode.FLOOR);
        format.setGroupingUsed(true);
        return format;
    });

    private TooltipText() {
    }

    public static String truncateDecimal(double d, int places) {
        NumberFormat format = NUMBER_FORMAT.get();
        format.setMaximumFractionDigits(places);
        return format.format(d);
    }

    @Contract(pure = true, value = "_ -> new")
    public static @NotNull MutableComponent formatNumber(long amount) {
        return Component.literal(NUMBER_FORMAT.get().format(amount));
    }

    @Contract(pure = true, value = "_ -> new")
    public static @NotNull MutableComponent formatEnergy(long amount) {
        return formatNumber(amount).append(Component.translatable(Constant.TranslationKey.UNIT_GJ));
    }

    @Contract(pure = true, value = "_, _ -> new")
    public static @NotNull MutableComponent formatFluid(long amount, boolean forceDetail) {
        if (!forceDetail && MachineLib.CONFIG.fluidUnits() == Config.FluidUnits.MILLIBUCKET) {
            return Component.literal(truncateDecimal((double) amount / ((double) (FluidConstants.BUCKET / 1000)), 0)).append(Component.translatable(Constant.TranslationKey.UNIT_MILLIBUCKET));
        }
        return Component.literal(NUMBER_FORMAT.get().format(amount));
    }

    public static void createFluidTooltip(@NotNull List<Component> tooltip, @Nullable Fluid fluid, @Nullable DataComponentPatch components, long amount, long capacity, boolean detailed) {
        if (amount == 0) {
            tooltip.add(Component.translatable(Constant.TranslationKey.TANK_EMPTY).setStyle(Constant.Text.GRAY_STYLE));
            return;
        }

        assert fluid != null;
        tooltip.add(Component.translatable(Constant.TranslationKey.TANK_CONTENTS).setStyle(Constant.Text.GRAY_STYLE).append(FluidVariantAttributes.getName(FluidVariant.of(fluid, components == null ? DataComponentPatch.EMPTY : components))));
        tooltip.add(Component.translatable(Constant.TranslationKey.TANK_AMOUNT).setStyle(Constant.Text.GRAY_STYLE).append(formatFluid(amount, detailed).setStyle(Style.EMPTY.withColor(ChatFormatting.WHITE))));

        if (capacity != -1) {
            tooltip.add(Component.translatable(Constant.TranslationKey.TANK_CAPACITY).setStyle(Constant.Text.GRAY_STYLE).append(formatFluid(capacity, detailed).setStyle(Style.EMPTY.withColor(ChatFormatting.WHITE))));
        }
    }

}
