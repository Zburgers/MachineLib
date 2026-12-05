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

package dev.galacticraft.machinelib.impl.storage.slot;

import dev.galacticraft.machinelib.api.filter.ResourceFilter;
import dev.galacticraft.machinelib.api.storage.slot.ItemResourceSlot;
import dev.galacticraft.machinelib.api.storage.slot.display.ItemSlotDisplay;
import dev.galacticraft.machinelib.api.transfer.TransferType;
import dev.galacticraft.machinelib.api.util.ItemStackUtil;
import dev.galacticraft.machinelib.impl.util.Utils;
import net.fabricmc.fabric.api.lookup.v1.item.ItemApiLookup;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.component.DataComponentPatch;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ItemResourceSlotImpl extends ResourceSlotImpl<Item> implements ItemResourceSlot {
    private static final String RECIPES_KEY = "Recipes";
    private final @Nullable ItemSlotDisplay display;
    private long cachedExpiry = -1;

    private @Nullable Set<Identifier> recipes = null;
    private @Nullable SingleSlotStorage<ItemVariant> cachedStorage = null;
    private @Nullable ItemApiLookup<?, ContainerItemContext> cachedLookup = null;
    private @Nullable Object cachedApi = null;

    public ItemResourceSlotImpl(@NotNull TransferType transferType, @Nullable ItemSlotDisplay display, @NotNull ResourceFilter<Item> externalFilter, int capacity) {
        super(transferType, externalFilter, capacity);
        assert capacity > 0 && capacity <= 64;
        this.display = display;
    }

    @Override
    public long getRealCapacity() {
        assert this.isSane();
        return Math.min(this.capacity, this.resource == null ? 64 : this.resource.getDefaultMaxStackSize());
    }

    @Override
    public long getCapacityFor(@NotNull Item item, @NotNull DataComponentPatch components) {
        Integer limit = components.get(item.components(), DataComponents.MAX_STACK_SIZE);
        if (limit != null) {
            return Math.min(this.capacity, limit);
        }
        return Math.min(this.capacity, item.getDefaultMaxStackSize());
    }

    @Override
    public @Nullable Item consumeOne() {
        DataComponentPatch tag = this.components;
        Item resource = this.extractOne();
        if (resource == null) return null;
        this.insertRemainder(resource, tag, 1);
        return resource;
    }

    @Override
    public boolean consumeOne(@NotNull Item resource, @Nullable DataComponentPatch components) {
        DataComponentPatch actual = this.components;
        if (this.extractOne(resource, components)) {
            this.insertRemainder(resource, actual, 1);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public long consume(long amount) {
        Item item = this.resource;
        if (item == null) return 0;
        DataComponentPatch components = this.components;
        long consumed = this.extract(amount);
        if (consumed > 0) {
            this.insertRemainder(item, components, 1);
            return consumed;
        }
        return consumed;
    }

    @Override
    public long consume(@NotNull Item resource, @Nullable DataComponentPatch components, long amount) {
        DataComponentPatch actual = this.components;
        long consumed = this.extract(resource, components, amount);
        if (consumed > 0) {
            this.insertRemainder(resource, actual, (int) consumed);
        }
        return consumed;
    }

    private void insertRemainder(@NotNull Item resource, @NotNull DataComponentPatch tag, int extracted) {
        if (this.isEmpty()) {
            ItemStackTemplate template = ItemStackUtil.of(resource, tag, extracted).getCraftingRemainder();
            if (template != null) {
                ItemStack remainder = template.create();
                this.insert(remainder.getItem(), remainder.getComponentsPatch(), remainder.getCount());
            }
        }
    }

    @Override
    public @Nullable ItemSlotDisplay getDisplay() {
        return this.display;
    }

    @Override
    public @NotNull CompoundTag createTag() {
        return this.createTag(NbtOps.INSTANCE);
    }

    @Override
    public @NotNull CompoundTag createTag(DynamicOps<Tag> ops) {
        CompoundTag tag = new CompoundTag();

        // If the slot is empty, return an empty tag
        if (this.isEmpty()) return tag;

        tag.putString(RESOURCE_KEY, BuiltInRegistries.ITEM.getKey(this.resource).toString());
        tag.putInt(AMOUNT_KEY, (int) this.amount);

        // Only write the components if we have components
        if (!this.components.isEmpty()) {
            tag.put(COMPONENTS_KEY, DataComponentPatch.CODEC.encodeStart(ops, this.components).getOrThrow());
        }

        // Only write the recipes if we have recipes
        if (this.transferMode() == TransferType.OUTPUT && this.recipes != null) {
            ListTag recipeTag = new ListTag();
            for (Identifier entry : this.recipes) {
                recipeTag.add(StringTag.valueOf(entry.toString()));
            }
            tag.put(RECIPES_KEY, recipeTag);
        }
        return tag;
    }

    @Override
    public void readTag(@NotNull CompoundTag tag) {
        this.readTag(tag, NbtOps.INSTANCE);
    }

    @Override
    public void readTag(@NotNull CompoundTag tag, DynamicOps<Tag> ops) {
        this.recipes = null;
        if (tag.isEmpty()) {
            this.setEmpty();
            return;
        }

        this.set(
                BuiltInRegistries.ITEM.getValue(Identifier.tryParse(tag.getStringOr(RESOURCE_KEY, ""))),
                tag.contains(COMPONENTS_KEY) ? DataComponentPatch.CODEC.parse(ops, tag.get(COMPONENTS_KEY)).getOrThrow() : DataComponentPatch.EMPTY,
                tag.getIntOr(AMOUNT_KEY, 0)
        );

        if (this.transferMode() == TransferType.OUTPUT && tag.get(RECIPES_KEY) instanceof ListTag list) {
            if (!list.isEmpty()) {
                this.recipes = new HashSet<>(list.size());
                for (int i = 0; i < list.size(); i++) {
                    list.getString(i).map(Identifier::tryParse).ifPresent(this.recipes::add);
                }
            }
        }

    }

    @Override
    public void writePacket(@NotNull RegistryFriendlyByteBuf buf) {
        if (this.amount > 0) {
            buf.writeInt((int) this.amount);
            buf.writeUtf(Utils.getShortId(BuiltInRegistries.ITEM.getKey(this.resource)));
            DataComponentPatch.STREAM_CODEC.encode(buf, this.components);
        } else {
            buf.writeInt(0);
        }
    }

    @Override
    public void readPacket(@NotNull RegistryFriendlyByteBuf buf) {
        int amount = buf.readInt();
        if (amount == 0) {
            this.setEmpty();
        } else {
            Item resource = BuiltInRegistries.ITEM.getValue(Identifier.parse(buf.readUtf()));
            DataComponentPatch tag = DataComponentPatch.STREAM_CODEC.decode(buf);
            this.set(resource, tag, amount);
        }
    }

    @Override
    public <A> @Nullable A find(ItemApiLookup<A, ContainerItemContext> lookup) {
        if (this.cachedExpiry != this.getModifications() || this.cachedLookup != lookup) {
            this.cachedExpiry = this.getModifications();
            this.cachedLookup = lookup;
            this.cachedApi = ItemResourceSlot.super.find(lookup);
        }
        return (A) this.cachedApi;
    }

    @Override
    public SingleSlotStorage<ItemVariant> getMainSlot() {
        if (this.cachedStorage == null) {
            this.cachedStorage = new InnerSingleSlotStorage();
        }
        return this.cachedStorage;
    }

    @Override
    public ItemVariant getItemVariant() {
        return ItemResourceSlotImpl.this.isEmpty() ? ItemVariant.blank() : ItemVariant.of(Objects.requireNonNull(ItemResourceSlotImpl.this.resource), ItemResourceSlotImpl.this.components);
    }

    @Override
    public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        return this.extract(resource.getItem(), resource.getComponentsPatch(), maxAmount, transaction);
    }

    @Override
    public long exchange(ItemVariant newVariant, long maxAmount, TransactionContext transaction) {
        StoragePreconditions.notBlankNotNegative(newVariant, maxAmount);

        if (newVariant.getItem() == this.resource && this.components.equals(newVariant.getComponentsPatch())) {
            return Math.min(this.amount, maxAmount);
        }

        if (this.amount == maxAmount && this.getCapacityFor(newVariant.getItem(), newVariant.getComponentsPatch()) >= maxAmount) {
            this.updateSnapshots(transaction);
            this.set(newVariant.getItem(), newVariant.getComponentsPatch(), maxAmount);
            return maxAmount;
        }

        return 0;
    }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        return this.insert(resource.getItem(), resource.getComponentsPatch(), maxAmount, transaction);
    }

    @Override
    public long insertOverflow(ItemVariant itemVariant, long maxAmount, TransactionContext context) {
        return this.parent.insert(itemVariant.getItem(), itemVariant.getComponentsPatch(), maxAmount, context);
    }

    @Override
    public List<SingleSlotStorage<ItemVariant>> getAdditionalSlots() {
        return Collections.emptyList();
    }

    @Override
    public boolean isSane() {
        return super.isSane() && this.resource != Items.AIR && this.amount <= Integer.MAX_VALUE;
    }

    @Override
    public @Nullable Set<Identifier> takeRecipes() {
        Set<Identifier> recipes1 = this.recipes;
        this.recipes = null;
        return recipes1;
    }

    @Override
    public void recipeCrafted(@NotNull Identifier id) {
        if (this.recipes == null) {
            if (this.transferMode() == TransferType.OUTPUT) {
                this.recipes = new HashSet<>();
            } else {
                return;
            }
        }
        this.recipes.add(id);
    }

    /**
     * A {@link SingleSlotStorage} implementation for this slot.
     * Used for fabric-api compatibility.
     * ItemResourceSlotImpl can't implement {@link SingleSlotStorage} directly due to conflicting methods.
     */
    private class InnerSingleSlotStorage implements SingleSlotStorage<ItemVariant> {
        @Override
        public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            return ItemResourceSlotImpl.this.insert(resource.getItem(), resource.getComponentsPatch(), maxAmount, transaction);
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            return ItemResourceSlotImpl.this.extract(resource.getItem(), resource.getComponentsPatch(), maxAmount, transaction);
        }

        @Override
        public boolean isResourceBlank() {
            return ItemResourceSlotImpl.this.isEmpty();
        }

        @Override
        public ItemVariant getResource() {
            return ItemResourceSlotImpl.this.isEmpty() ? ItemVariant.blank() : ItemVariant.of(Objects.requireNonNull(ItemResourceSlotImpl.this.resource), ItemResourceSlotImpl.this.components);
        }

        @Override
        public long getAmount() {
            return ItemResourceSlotImpl.this.getAmount();
        }

        @Override
        public long getCapacity() {
            return ItemResourceSlotImpl.this.getRealCapacity();
        }

        @Override
        public long getVersion() {
            return ItemResourceSlotImpl.this.getModifications();
        }
    }
}
