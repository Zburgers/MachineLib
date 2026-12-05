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

package dev.galacticraft.machinelib.client.impl.network;

import dev.galacticraft.machinelib.api.block.entity.MachineBlockEntity;
import dev.galacticraft.machinelib.api.menu.MachineMenu;
import dev.galacticraft.machinelib.client.api.event.MachineStatusEvents;
import dev.galacticraft.machinelib.impl.MachineLib;
import dev.galacticraft.machinelib.impl.network.s2c.BaseMachineUpdatePayload;
import dev.galacticraft.machinelib.impl.network.s2c.MachineStatusUpdatePayload;
import dev.galacticraft.machinelib.impl.network.s2c.MenuSyncPayload;
import dev.galacticraft.machinelib.impl.network.s2c.SideConfigurationUpdatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

public final class MachineLibClientPackets {
    private MachineLibClientPackets() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(BaseMachineUpdatePayload.TYPE, MachineLibClientPackets::apply);
        ClientPlayNetworking.registerGlobalReceiver(MachineStatusUpdatePayload.TYPE, MachineLibClientPackets::apply);
        ClientPlayNetworking.registerGlobalReceiver(SideConfigurationUpdatePayload.TYPE, MachineLibClientPackets::apply);
        ClientPlayNetworking.registerGlobalReceiver(MenuSyncPayload.TYPE, MachineLibClientPackets::apply);
    }

    private static void apply(BaseMachineUpdatePayload payload, ClientPlayNetworking.Context context) {
        ClientLevel level = context.client().level;
        if (level != null && level.getBlockEntity(payload.pos()) instanceof MachineBlockEntity machine) {
            payload.config().copyInto(machine.getIOConfig());
            machine.setActive(payload.active());
            machine.setChanged();
            machine.requestRerender();
        }
    }

    private static void apply(MachineStatusUpdatePayload payload, ClientPlayNetworking.Context context) {
        MachineStatusEvents.MACHINE_STATUS_CHANGED.invoker().onMachineStatusChanged(context.client(), context.player(), payload.pos(), payload.status(), payload.oldStatus());
    }

    private static void apply(SideConfigurationUpdatePayload payload, ClientPlayNetworking.Context context) {
        if (context.client().level.getBlockEntity(payload.pos()) instanceof MachineBlockEntity machine) {
            machine.getIOConfig().get(payload.face()).setOption(payload.resource(), payload.flow());
            machine.setChanged();
        }
    }

    private static void apply(MenuSyncPayload payload, ClientPlayNetworking.Context context) {
        int syncId = payload.buf().readVarInt();
        LocalPlayer player = context.player();
        if (player != null) {
            if (player.containerMenu instanceof MachineMenu<?> menu && syncId == menu.containerId) {
                menu.getData().handle(payload.buf());
            } else {
                if (player.containerMenu.containerId != 0) {
                    MachineLib.LOGGER.warn("Received menu sync packet for invalid menu ID: {} (active: {})", syncId, player.containerMenu.containerId);
                } else {
                    MachineLib.LOGGER.debug("Received menu sync packet for '{}' with no menu open", syncId);
                }
            }
        }
    }
}
