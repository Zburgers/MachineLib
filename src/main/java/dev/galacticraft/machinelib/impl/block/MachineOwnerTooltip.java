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

package dev.galacticraft.machinelib.impl.block;

import dev.galacticraft.machinelib.impl.Constant;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * Builds the "Owner: ..." line of machine item tooltips. Common code cannot resolve player names,
 * so the client installs a resolver that looks the profile up (as upstream did via
 * {@code SkullBlockEntity.fetchGameProfile}); until then the owner shows as "Unknown".
 */
@ApiStatus.Internal
public final class MachineOwnerTooltip {
    private static Function<UUID, Component> resolver = MachineOwnerTooltip::unresolved;

    private MachineOwnerTooltip() {
    }

    public static @NotNull Component unresolved(@NotNull UUID owner) {
        return Component.translatable(Constant.TranslationKey.OWNER_TOOLTIP,
                Component.translatable(Constant.TranslationKey.UNKNOWN).setStyle(Constant.Text.LIGHT_PURPLE_STYLE))
                .setStyle(Constant.Text.GRAY_STYLE);
    }

    public static @NotNull Component line(@NotNull UUID owner) {
        return resolver.apply(owner);
    }

    public static void setResolver(@NotNull Function<UUID, Component> resolver) {
        MachineOwnerTooltip.resolver = Objects.requireNonNull(resolver);
    }
}
