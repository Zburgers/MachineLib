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

package dev.galacticraft.machinelib.client.api.util;

import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import static dev.galacticraft.machinelib.impl.Constant.ScreenTexture.OVERLAY_BARS;
import static dev.galacticraft.machinelib.impl.Constant.TextureCoordinate.*;

public final class GraphicsUtil {
    private GraphicsUtil() {
    }

    public static void drawCapacitor(GuiGraphicsExtractor graphics, int x, int y, long capacity, long amount, boolean oxygen) {
        int fgU = ENERGY_U;
        int fgV = ENERGY_V;
        int bgU = ENERGY_BACKGROUND_U;
        int bgV = ENERGY_BACKGROUND_V;
        if (oxygen) {
            fgU = OXYGEN_U;
            fgV = OXYGEN_V;
            bgU = OXYGEN_BACKGROUND_U;
            bgV = OXYGEN_BACKGROUND_V;
        }

        float scale = (float) ((double) amount / (double) capacity);

        // We are actually rendering the background in front of the foreground because it is neater this way round
        graphics.blit(RenderPipelines.GUI_TEXTURED, OVERLAY_BARS, x, y, fgU, fgV, OVERLAY_WIDTH, OVERLAY_HEIGHT, OVERLAY_TEX_WIDTH, OVERLAY_TEX_HEIGHT);
        graphics.blit(RenderPipelines.GUI_TEXTURED, OVERLAY_BARS, x, y, bgU, bgV, OVERLAY_WIDTH, (int) (OVERLAY_HEIGHT * (1 - scale)), OVERLAY_TEX_WIDTH, OVERLAY_TEX_HEIGHT);
    }

    public static void drawFluid(GuiGraphicsExtractor graphics, int x, int y, int width, int height, long capacity, FluidVariant variant, long available) {
        if (variant.isBlank() || capacity <= 0 || available <= 0) {
            return;
        }

        var models = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
        TextureAtlasSprite sprite = models.get(variant.getFluid().defaultFluidState()).stillMaterial().sprite();
        int color = FluidVariantRendering.getColor(variant) | 0xFF000000;
        int fluidHeight = (int) (Math.min((double) available / capacity, 1.0) * height);
        if (fluidHeight == 0) {
            return;
        }
        int startY = FluidVariantAttributes.isLighterThanAir(variant) ? y : y + height - fluidHeight;
        int endY = startY + fluidHeight;

        graphics.enableScissor(x, startY, x + width, endY);
        try {
            for (int tileX = x; tileX < x + width; tileX += 16) {
                for (int tileY = startY; tileY < endY; tileY += 16) {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, tileX, tileY, 16, 16, color);
                }
            }
        } finally {
            graphics.disableScissor();
        }
    }

    public static void highlightElement(GuiGraphicsExtractor graphics, int left, int top, int x, int y, int width, int height, int color) {
        color |= (0xFF << 24);
        color ^= (0b1110000 << 24);
        graphics.fill(left + x, top + y, left + x + width, top + y + height, color);
    }
}
