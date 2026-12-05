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

import dev.galacticraft.machinelib.api.machine.MachineRenderData;
import dev.galacticraft.machinelib.api.machine.configuration.IOConfig;
import dev.galacticraft.machinelib.api.machine.configuration.IOFace;
import dev.galacticraft.machinelib.api.transfer.ResourceFlow;
import dev.galacticraft.machinelib.api.transfer.ResourceType;
import dev.galacticraft.machinelib.api.util.BlockFace;
import dev.galacticraft.machinelib.client.api.model.MachineTextureBase;
import dev.galacticraft.machinelib.client.api.model.TextureProvider;
import dev.galacticraft.machinelib.impl.Constant;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class MachineBakedModel implements BlockStateModel {
    private final TextureProvider.BoundTextureProvider provider;
    private final MachineTextureBase.Bound base;
    private final BlockStateModelPart fallback;
    private final Material.Baked particle;
    private final int materialFlags;

    public MachineBakedModel(TextureProvider.BoundTextureProvider provider, MachineTextureBase.Bound base) {
        this.provider = provider;
        this.base = base;
        this.particle = new Material.Baked(provider.getParticle() == null ? base.base() : provider.getParticle(), false);
        var quads = new QuadCollection.Builder();
        QuadEmitter emitter = Renderer.get().quadEmitter(quad -> quads.addCulledFace(quad.nominalFace(),
                quad.toBakedQuad(getSprite(null, BlockFace.from(Direction.NORTH, quad.nominalFace()), null))));
        emitCube(emitter, null, Direction.NORTH, null, face -> false);
        this.fallback = new SimpleModelWrapper(quads.build(), true, this.particle);
        this.materialFlags = computeMaterialFlags(provider, base);
    }

    /**
     * ORs the vanilla material flags of every sprite this model can emit (any face, any IO config),
     * mirroring {@code BakedQuad.MaterialInfo#flags()} for full-face quads.
     */
    private static int computeMaterialFlags(TextureProvider.BoundTextureProvider provider, MachineTextureBase.Bound base) {
        int flags = 0;
        for (TextureAtlasSprite sprite : new TextureAtlasSprite[]{
                provider.front(), provider.back(), provider.left(), provider.right(), provider.top(), provider.bottom(),
                provider.particle(), provider.topOverride(),
                base.base(),
                base.machineEnergyIn(), base.machineEnergyOut(), base.machineEnergyBoth(),
                base.machineItemIn(), base.machineItemOut(), base.machineItemBoth(),
                base.machineFluidIn(), base.machineFluidOut(), base.machineFluidBoth(),
                base.machineAnyIn(), base.machineAnyOut(), base.machineAnyBoth()}) {
            if (sprite == null) continue;
            if (sprite.contents().transparency().hasTranslucent()) flags |= BakedQuad.FLAG_TRANSLUCENT;
            if (sprite.contents().isAnimated()) flags |= BakedQuad.FLAG_ANIMATED;
        }
        return flags;
    }

    public TextureAtlasSprite getSprite(@Nullable BlockState state, @NotNull BlockFace face, @Nullable IOConfig config) {
        if (config != null) {
            IOFace ioFace = config.get(face);
            ResourceType type = ioFace.getType();
            if (type == ResourceType.OVERRIDE) {
                return this.base.base();
            } else if (type != ResourceType.NONE) {
                ResourceFlow flow = ioFace.getFlow();

                switch (flow) {
                    case INPUT -> {
                        switch (type) {
                            case ENERGY -> {
                                return this.base.machineEnergyIn();
                            }
                            case ITEM -> {
                                return this.base.machineItemIn();
                            }
                            case FLUID -> {
                                return this.base.machineFluidIn();
                            }
                            case ANY -> {
                                return this.base.machineAnyIn();
                            }
                        }
                    }
                    case OUTPUT -> {
                        switch (type) {
                            case ENERGY -> {
                                return this.base.machineEnergyOut();
                            }
                            case ITEM -> {
                                return this.base.machineItemOut();
                            }
                            case FLUID -> {
                                return this.base.machineFluidOut();
                            }
                            case ANY -> {
                                return this.base.machineAnyOut();
                            }
                        }
                    }
                    case BOTH -> {
                        switch (type) {
                            case ENERGY -> {
                                return this.base.machineEnergyBoth();
                            }
                            case ITEM -> {
                                return this.base.machineItemBoth();
                            }
                            case FLUID -> {
                                return this.base.machineFluidBoth();
                            }
                            case ANY -> {
                                return this.base.machineAnyBoth();
                            }
                        }
                    }
                }
            }
        }

        if (state == null) {
            TextureAtlasSprite override = this.provider.getItemOverride(face);
            if (override != null) return override;
        }
        TextureAtlasSprite sprite = this.provider.getSprite(face);
        return sprite == null ? this.base.base() : sprite;
    }

    public TextureProvider.BoundTextureProvider getProvider() {
        return provider;
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
                          RandomSource random, Predicate<Direction> cullTest) {
        Object data = level.getBlockEntityRenderData(pos);
        IOConfig config = data instanceof MachineRenderData renderData ? renderData.getIOConfig() : null;
        emitCube(emitter, state, state.getValue(BlockStateProperties.HORIZONTAL_FACING), config, cullTest);
    }

    private void emitCube(QuadEmitter emitter, @Nullable BlockState state, Direction facing,
                          @Nullable IOConfig config, Predicate<Direction> cullTest) {
        for (Direction side : Constant.Cache.DIRECTIONS) {
            if (!cullTest.test(side)) {
                TextureAtlasSprite sprite = getSprite(state, BlockFace.from(facing, side), config);
                emitter.square(side, 0, 0, 1, 1, 0)
                        .materialBake(new Material.Baked(sprite, false), MutableQuadView.BAKE_LOCK_UV)
                        .color(-1, -1, -1, -1).emit();
            }
        }
    }

    List<BakedQuad> itemQuads(@Nullable IOConfig config) {
        List<BakedQuad> quads = new ArrayList<>(6);
        QuadEmitter emitter = Renderer.get().quadEmitter(quad -> quads.add(quad.toBakedQuad(
                getSprite(null, BlockFace.from(Direction.NORTH, quad.nominalFace()), config))));
        emitCube(emitter, null, Direction.NORTH, config, face -> false);
        return List.copyOf(quads);
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
        output.add(this.fallback);
    }

    @Override
    public Material.Baked particleMaterial() {
        return this.particle;
    }

    @Override
    public int materialFlags() {
        return this.materialFlags;
    }
}
