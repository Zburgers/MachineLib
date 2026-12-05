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

package dev.galacticraft.machinelib.client.impl.model;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.galacticraft.machinelib.client.api.model.MachineTextureBase;
import dev.galacticraft.machinelib.client.api.model.TextureProvider;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.minecraft.resources.Identifier;

public final class MachineModelLoadingPlugin implements PreparableModelLoadingPlugin<MachineModelDataLoader> {
    public static final String MARKER = "machinelib:type";
    public static final String BASE_TYPE = "base";
    public static final String MACHINE_TYPE = "machine";
    public static final String DEFAULT_MACHINE_BASE = "machine/base";
    public static final MachineModelLoadingPlugin INSTANCE = new MachineModelLoadingPlugin();

    @Override
    public void initialize(MachineModelDataLoader data, ModelLoadingPlugin.Context context) {
        data.itemOverrides().forEach(override -> context.addModel(ExtraModelKey.create(override::toString),
                new SimpleUnbakedExtraModel<>(override, (model, baker) -> model)));
        context.modifyModelOnLoad().register((model, loadContext) -> {
            Identifier id = loadContext.id();
            var json = data.getMachine(id);
            if (json != null) {
                TextureProvider textures = TextureProvider.CODEC.parse(JsonOps.INSTANCE, json.get("data")).getOrThrow();
                JsonElement baseId = json.get("base");
                Identifier base = baseId == null ? id.withPath(DEFAULT_MACHINE_BASE) : Identifier.parse(baseId.getAsString());
                JsonElement override = json.get("item_override");
                return new MachineUnbakedModel(id, textures, base,
                        override == null ? null : Identifier.parse(override.getAsString()));
            }
            MachineTextureBase base = data.getBase(id);
            return base == null ? model : base;
        });
    }
}
