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
import dev.galacticraft.machinelib.impl.mixin.RegistryLoadTaskAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryLoadTask;
import net.minecraft.resources.ResourceKey;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MachineGameTestRegistration {
    private static final ResourceKey<TestEnvironmentDefinition<?>> DEFAULT_ENVIRONMENT =
            ResourceKey.create(Registries.TEST_ENVIRONMENT, Identifier.withDefaultNamespace("default"));
    private static List<Map.Entry<Identifier, MachineTestDefinition>> tests = List.of();

    private MachineGameTestRegistration() {
    }

    public static void register() {
        List<Map.Entry<Identifier, MachineTestDefinition>> collected = new java.util.ArrayList<>();
        for (var entry : FabricLoader.getInstance().getEntrypointContainers("machinelib-gametest", SimpleGameTest.class)) {
            String namespace = entry.getProvider().getMetadata().getId();
            for (MachineTestDefinition test : entry.getEntrypoint().registerTests()) {
                Identifier id = Identifier.fromNamespaceAndPath(namespace, test.name().toLowerCase(Locale.ROOT));
                Registry.register(BuiltInRegistries.TEST_FUNCTION, id, test.test());
                collected.add(Map.entry(id, test));
            }
        }
        tests = List.copyOf(collected);
    }

    /**
     * Called (via {@code RegistryDataLoaderMixin}) once all registries of a dynamic registry load have finished
     * loading and before they freeze, so no other thread is writing to them.
     */
    @SuppressWarnings("unchecked")
    public static void registerInstances(List<RegistryLoadTask<?>> loadTasks) {
        if (tests.isEmpty()) {
            return;
        }
        WritableRegistry<GameTestInstance> instances = null;
        WritableRegistry<TestEnvironmentDefinition<?>> environments = null;
        for (RegistryLoadTask<?> task : loadTasks) {
            WritableRegistry<?> registry = ((RegistryLoadTaskAccessor) task).machinelib$getRegistry();
            if (registry.key() == Registries.TEST_INSTANCE) {
                instances = (WritableRegistry<GameTestInstance>) registry;
            } else if (registry.key() == Registries.TEST_ENVIRONMENT) {
                environments = (WritableRegistry<TestEnvironmentDefinition<?>>) registry;
            }
        }
        if (instances == null || environments == null) {
            return;
        }

        Holder<TestEnvironmentDefinition<?>> environment = environments.getOrThrow(DEFAULT_ENVIRONMENT);
        for (var entry : tests) {
            Identifier id = entry.getKey();
            MachineTestDefinition test = entry.getValue();
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, test.structure(),
                    test.maxTicks(), test.setupTicks(), true);
            Registry.register(instances, id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }
}
