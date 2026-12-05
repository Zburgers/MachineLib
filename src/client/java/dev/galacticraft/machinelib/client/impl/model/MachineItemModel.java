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

import com.mojang.serialization.MapCodec;
import dev.galacticraft.machinelib.api.machine.configuration.IOConfig;
import dev.galacticraft.machinelib.impl.Constant;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

public record MachineItemModel(Identifier model) implements ItemModel.Unbaked {
    public static final MapCodec<MachineItemModel> CODEC = Identifier.CODEC.fieldOf("model")
            .xmap(MachineItemModel::new, MachineItemModel::model);

    private static final ItemTransform THIRD_PERSON = new ItemTransform(new Vector3f(75, 45, 0), new Vector3f(0, 0.15625f, 0), new Vector3f(0.375f));
    private static final ItemTransform FIRST_PERSON = new ItemTransform(new Vector3f(0, 135, 0), new Vector3f(), new Vector3f(0.4f));
    private static final ItemTransform FIXED = new ItemTransform(new Vector3f(), new Vector3f(), new Vector3f(0.5f));
    private static final ItemTransforms TRANSFORMS = new ItemTransforms(THIRD_PERSON, THIRD_PERSON, FIRST_PERSON, FIRST_PERSON,
            ItemTransform.NO_TRANSFORM, new ItemTransform(new Vector3f(30, 225, 0), new Vector3f(), new Vector3f(0.625f)),
            new ItemTransform(new Vector3f(), new Vector3f(0, 0.1875f, 0), new Vector3f(0.25f)), FIXED, FIXED);

    @Override
    public MapCodec<MachineItemModel> type() {
        return CODEC;
    }

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {
        resolver.markDependency(this.model);
    }

    @Override
    public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
        var baker = context.blockModelBaker();
        var source = (MachineUnbakedModel) baker.getModel(this.model).wrapped();
        if (source.itemOverride() != null) {
            return new CuboidItemModelWrapper.Unbaked(source.itemOverride(), Optional.empty(), List.of())
                    .bake(context, transformation);
        }

        var baked = source.bake(baker);
        var properties = new ModelRenderProperties(true, baked.particleMaterial(), TRANSFORMS);
        var defaultQuads = baked.itemQuads(null);
        var extents = CuboidItemModelWrapper.computeExtents(defaultQuads);
        // Quads depend only on the 6-byte IO configuration; cache them instead of rebuilding every frame.
        com.google.common.cache.LoadingCache<java.nio.ByteBuffer, List<BakedQuad>> configuredQuads =
                com.google.common.cache.CacheBuilder.newBuilder().maximumSize(256)
                        .build(com.google.common.cache.CacheLoader.from(key -> {
                            byte[] bytes = new byte[key.remaining()];
                            key.duplicate().get(bytes);
                            var config = new IOConfig();
                            config.readTag(new ByteArrayTag(bytes));
                            return baked.itemQuads(config);
                        }));
        return (output, stack, resolver, display, level, owner, seed) -> {
            var layer = output.newLayer();
            layer.setExtents(() -> extents);
            layer.setLocalTransform(transformation);
            properties.applyToLayer(layer, display);

            List<BakedQuad> quads = defaultQuads;
            var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
            if (data != null && data.getUnsafe().get(Constant.Nbt.CONFIGURATION) instanceof ByteArrayTag tag) {
                output.appendModelIdentityElement(tag.copy());
                quads = configuredQuads.getUnchecked(java.nio.ByteBuffer.wrap(tag.getAsByteArray().clone()));
            }
            if (stack.hasFoil()) {
                layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
                output.appendModelIdentityElement(ItemStackRenderState.FoilType.STANDARD);
                output.setAnimated();
            }
            output.appendModelIdentityElement(baked);
            layer.prepareQuadList().addAll(quads);
            if (quads.stream().anyMatch(quad -> quad.materialInfo().sprite().contents().isAnimated())) {
                output.setAnimated();
            }
        };
    }
}
