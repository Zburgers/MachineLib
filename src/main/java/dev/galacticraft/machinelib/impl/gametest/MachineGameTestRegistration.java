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

package dev.galacticraft.machinelib.impl.gametest;

import dev.galacticraft.machinelib.api.gametest.MachineTestDefinition;
import dev.galacticraft.machinelib.api.gametest.SimpleGameTest;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import java.util.Locale;

public final class MachineGameTestRegistration {
    private MachineGameTestRegistration() {
    }

    public static void register() {
        for (var entry : FabricLoader.getInstance().getEntrypointContainers("machinelib-gametest", SimpleGameTest.class)) {
            String namespace = entry.getProvider().getMetadata().getId();
            for (MachineTestDefinition test : entry.getEntrypoint().registerTests()) {
                Identifier id = Identifier.fromNamespaceAndPath(namespace, test.name().toLowerCase(Locale.ROOT));
                Registry.register(BuiltInRegistries.TEST_FUNCTION, id, test.test());
                DynamicRegistrySetupCallback.EVENT.register(view -> {
                    var instances = view.getOptional(Registries.TEST_INSTANCE);
                    var environments = view.getOptional(Registries.TEST_ENVIRONMENT);
                    if (instances.isPresent() && environments.isPresent()) {
                        view.registerEntryAdded(Registries.TEST_ENVIRONMENT, (rawId, environmentId, environment) -> {
                            if (environmentId.equals(Identifier.withDefaultNamespace("default"))) {
                                var key = ResourceKey.create(Registries.TEST_ENVIRONMENT, environmentId);
                                TestData<net.minecraft.core.Holder<net.minecraft.gametest.framework.TestEnvironmentDefinition<?>>> data = new TestData<>(environments.get().getOrThrow(key), test.structure(), test.maxTicks(),
                                        test.setupTicks(), true);
                                Registry.register(instances.get(), id, new FunctionGameTestInstance(
                                        ResourceKey.create(Registries.TEST_FUNCTION, id), data));
                            }
                        });
                    }
                });
            }
        }
    }
}
