package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.holdersets.HolderSetType;
import net.neoforged.neoforge.registries.holdersets.ICustomHolderSet;

import java.util.List;
import java.util.Optional;

/** Data-driven enchantments share the same type check as staff gameplay, including subclasses. */
public final class StaffHolderSet<T> extends HolderSet.ListBacked<T> implements ICustomHolderSet<T> {
    public static final DeferredRegister<HolderSetType> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.HOLDER_SET_TYPES, ProgrammableStaff.MODID);
    private static final Holder<HolderSetType> TYPE = TYPES.register("staves", Type::new);

    private final HolderLookup.RegistryLookup<T> lookup;
    private final List<Holder<T>> staves;

    private StaffHolderSet(HolderLookup.RegistryLookup<T> lookup) {
        this.lookup = lookup;
        this.staves = lookup.listElements().filter(this::contains).<Holder<T>>map(holder -> holder).toList();
    }

    @Override
    public boolean contains(Holder<T> holder) {
        return holder.value() instanceof StaffItem;
    }

    @Override
    protected List<Holder<T>> contents() {
        return staves;
    }

    @Override
    public Either<TagKey<T>, List<Holder<T>>> unwrap() {
        return Either.right(staves);
    }

    @Override
    public Optional<TagKey<T>> unwrapKey() {
        return Optional.empty();
    }

    @Override
    public HolderSetType type() {
        return TYPE.value();
    }

    private static final class Type implements HolderSetType {
        @Override
        public <T> MapCodec<StaffHolderSet<T>> makeCodec(ResourceKey<? extends Registry<T>> registry,
                                                         Codec<Holder<T>> elementCodec, boolean forceList) {
            return RegistryOps.retrieveRegistryLookup(registry).xmap(StaffHolderSet::new, set -> set.lookup);
        }

        @Override
        public <T> StreamCodec<RegistryFriendlyByteBuf, StaffHolderSet<T>> makeStreamCodec(
                ResourceKey<? extends Registry<T>> registry) {
            // No per-item IDs on the wire. Rebuild against the receiving side's synced registry.
            return StreamCodec.of((buf, set) -> {
                if (!registry.equals(set.lookup.key())) throw new IllegalArgumentException("Wrong staff registry");
            }, buf -> new StaffHolderSet<>(buf.registryAccess().lookupOrThrow(registry)));
        }
    }
}
