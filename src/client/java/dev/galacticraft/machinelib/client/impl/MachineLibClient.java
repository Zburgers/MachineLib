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

package dev.galacticraft.machinelib.client.impl;

import com.google.common.base.Charsets;
import com.google.gson.internal.Streams;
import com.google.gson.stream.JsonReader;
import dev.galacticraft.machinelib.client.impl.model.MachineModelDataLoader;
import dev.galacticraft.machinelib.client.impl.model.MachineModelLoadingPlugin;
import dev.galacticraft.machinelib.client.impl.network.MachineLibClientPackets;
import net.fabricmc.api.ClientModInitializer;
import dev.galacticraft.machinelib.api.block.MachineBlock;
import dev.galacticraft.machinelib.client.api.util.DisplayUtil;
import dev.galacticraft.machinelib.impl.Constant;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import java.util.Optional;
import net.minecraft.network.chat.MutableComponent;
import dev.galacticraft.machinelib.impl.block.MachineOwnerTooltip;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.CompletableFuture;

@ApiStatus.Internal
public final class MachineLibClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel.register(Constant.id("machine"),
                dev.galacticraft.machinelib.client.impl.model.MachineBlockModel.CODEC);
        net.minecraft.client.renderer.item.ItemModels.ID_MAPPER.put(Constant.id("machine"),
                dev.galacticraft.machinelib.client.impl.model.MachineItemModel.CODEC);
        PreparableModelLoadingPlugin.register((state, executor) -> CompletableFuture.supplyAsync(() -> {
            var data = new MachineModelDataLoader();
            state.resourceManager().listResources("models/machine", id -> id.getPath().endsWith(".json"))
                    .forEach((id, resource) -> {
                        try (JsonReader reader = new JsonReader(new InputStreamReader(resource.open(), Charsets.UTF_8))) {
                            String path = id.getPath();
                            data.register(id.withPath(path.substring("models/".length(), path.length() - ".json".length())),
                                    Streams.parse(reader));
                        } catch (IOException exception) {
                            throw new java.io.UncheckedIOException("Could not read machine model " + id, exception);
                        }
                    });
            return data;
        }, executor), MachineModelLoadingPlugin.INSTANCE);

        MachineLibClientPackets.register();
        MachineOwnerTooltip.setResolver(owner -> {
            Optional<GameProfile> profile = MachineProfiles.get(owner).getNow(Optional.empty());
            MutableComponent name = profile.isPresent()
                    ? Component.literal(profile.get().name())
                    : Component.translatable(Constant.TranslationKey.UNKNOWN);
            MutableComponent line = Component.translatable(Constant.TranslationKey.OWNER_TOOLTIP,
                    name.setStyle(Constant.Text.LIGHT_PURPLE_STYLE)).setStyle(Constant.Text.GRAY_STYLE);
            if (Minecraft.getInstance().hasControlDown()) {
                line.append(Component.literal(" (" + owner + ")").setStyle(Constant.Text.AQUA_STYLE));
            }
            return line;
        });
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof MachineBlock machine) {
                if (Minecraft.getInstance().hasShiftDown()) {
                    lines.addAll(DisplayUtil.wrapText(Component.translatable(machine.getDescriptionId() + ".description")
                            .withStyle(Constant.Text.GRAY_STYLE), 150));
                } else {
                    lines.add(Component.translatable(Constant.TranslationKey.PRESS_SHIFT).setStyle(Constant.Text.DARK_GRAY_STYLE));
                }
                machine.appendHoverText(stack, context, lines, flag);
            }
        });
    }
}
