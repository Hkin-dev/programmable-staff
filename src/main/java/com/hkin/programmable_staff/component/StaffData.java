package com.hkin.programmable_staff.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.compat.PreviousRelease;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public record StaffData(int mana, int lastRegenTick, int cooldownUntilTick, int upgradeCount, List<ResourceLocation> runes) {
    public static final ResourceLocation EMPTY_SLOT = ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "empty_slot");
    public static final StaffData EMPTY = new StaffData(-1, 0, 0, 0, List.of());

    public static final Codec<StaffData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.optionalFieldOf("mana", -1).forGetter(StaffData::mana),
                    Codec.INT.optionalFieldOf("lastRegenTick", 0).forGetter(StaffData::lastRegenTick),
                    Codec.INT.optionalFieldOf("cooldownUntilTick", 0).forGetter(StaffData::cooldownUntilTick),
                    Codec.INT.fieldOf("upgradeCount").forGetter(StaffData::upgradeCount),
                    ResourceLocation.CODEC.xmap(PreviousRelease::currentId, Function.identity())
                            .listOf().fieldOf("runes").forGetter(StaffData::runes)
            ).apply(instance, StaffData::new));

    public static final StreamCodec<ByteBuf, StaffData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, StaffData::mana,
            ByteBufCodecs.INT, StaffData::lastRegenTick,
            ByteBufCodecs.INT, StaffData::cooldownUntilTick,
            ByteBufCodecs.INT, StaffData::upgradeCount,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), StaffData::runes,
            StaffData::new);

    public boolean isUninitialized() {
        return mana < 0;
    }

    public StaffData initialized(int maxMana, int gameTime) {
        if (!isUninitialized()) {
            return mana > maxMana ? withMana(maxMana, gameTime) : this;
        }
        return new StaffData(maxMana, gameTime, cooldownUntilTick, upgradeCount, runes);
    }

    public StaffData regenerated(int gameTime, int maxMana, int manaRegenPerSecond) {
        return regeneratedTenths(gameTime, maxMana, manaRegenPerSecond * 10);
    }

    public StaffData regeneratedTenths(int gameTime, int maxMana, int regenTenths) {
        StaffData data = initialized(maxMana, gameTime);
        int elapsedTicks = Math.max(0, gameTime - data.lastRegenTick);
        int restoredMana = (int) Math.min(maxMana, (long) elapsedTicks * regenTenths / 200);
        if (restoredMana <= 0) {
            return data;
        }
        return new StaffData(Math.min(maxMana, data.mana + restoredMana), gameTime, data.cooldownUntilTick, data.upgradeCount, data.runes);
    }

    public StaffData withMana(int newMana, int gameTime) {
        return new StaffData(Math.max(0, newMana), gameTime, cooldownUntilTick, upgradeCount, runes);
    }

    public StaffData afterCast(int newMana, int gameTime, int newCooldownUntilTick, List<ResourceLocation> remainingRunes) {
        return new StaffData(Math.max(0, newMana), gameTime, Math.max(gameTime, newCooldownUntilTick), upgradeCount, remainingRunes);
    }

    public boolean hasEmptySlot(int maxSlots) {
        return filledRuneCount() < maxSlots;
    }

    public int filledRuneCount() {
        int count = 0;
        for (ResourceLocation rune : runes) {
            if (!isEmptySlot(rune)) {
                count++;
            }
        }
        return count;
    }

    public static boolean isEmptySlot(ResourceLocation rune) {
        return EMPTY_SLOT.equals(rune);
    }

    public StaffData withUpgradeCount(int newUpgradeCount) {
        return new StaffData(mana, lastRegenTick, cooldownUntilTick, newUpgradeCount, runes);
    }

    public StaffData withRuneInstalled(ResourceLocation runeId, int maxSlots) {
        if (!hasEmptySlot(maxSlots)) return this;
        List<ResourceLocation> newRunes = new ArrayList<>(runes);
        boolean installed = false;
        for (int i = 0; i < Math.min(maxSlots, newRunes.size()); i++) {
            if (isEmptySlot(newRunes.get(i))) {
                newRunes.set(i, runeId);
                installed = true;
                break;
            }
        }
        if (!installed) {
            newRunes.add(runeId);
        }
        return new StaffData(mana, lastRegenTick, cooldownUntilTick, upgradeCount, List.copyOf(newRunes));
    }

    public StaffData withRuneRemoved(int index) {
        if (index < 0 || index >= runes.size()) return this;
        List<ResourceLocation> newRunes = new ArrayList<>(runes);
        newRunes.remove(index);
        return new StaffData(mana, lastRegenTick, cooldownUntilTick, upgradeCount, List.copyOf(newRunes));
    }

    public boolean canUpgrade() {
        return upgradeCount < 7;
    }
}
