package com.hkin.programmable_staff.compat;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.ModMismatchEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import java.util.function.UnaryOperator;

/** Reads historical namespaces and merged rune IDs. Newly saved data uses the registered names. */
public final class PreviousRelease {
    private static final String NAMESPACE = "noitastaff";
    private static final String PREFIX = NAMESPACE + "_";
    private static final String PAYLOAD = "payload_runes_";
    private static final DefaultArtifactVersion LAST_VERSION = new DefaultArtifactVersion("0.18.2");

    private PreviousRelease() {}

    public static void onModMismatch(ModMismatchEvent event) {
        event.getVersionDifference(NAMESPACE)
                .filter(change -> change.isMissing() && change.oldVersion().compareTo(LAST_VERSION) <= 0)
                .ifPresent(change -> event.markResolved(NAMESPACE));
    }

    public static void registerAliases(DeferredRegister<?>... registries) {
        for (String namespace : new String[]{NAMESPACE, ProgrammableStaff.MODID}) {
            ModItems.ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(namespace, "rune_heal_self"),
                    ModItems.ref("rune_effect_heal").getId());
        }
        for (var registry : registries) {
            for (var entry : registry.getEntries()) {
                ResourceLocation id = entry.getId();
                registry.addAlias(ResourceLocation.fromNamespaceAndPath(NAMESPACE, id.getPath()), id);
            }
        }
    }

    public static ResourceLocation currentId(ResourceLocation id) {
        if (!NAMESPACE.equals(id.getNamespace()) && !ProgrammableStaff.MODID.equals(id.getNamespace())) return id;
        String path = switch (id.getPath()) {
            case "rune_heal_self" -> "rune_effect_heal";
            case "recipes/misc/rune_heal_self" -> "recipes/misc/rune_effect_heal";
            default -> id.getPath();
        };
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path);
    }

    private static String currentId(String id) {
        if (!id.startsWith(NAMESPACE + ":") && !id.startsWith(ProgrammableStaff.MODID + ":")) return id;
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        return parsed == null ? id : currentId(parsed).toString();
    }

    public static void readEntity(CompoundTag entity) {
        if (entity.contains("Tags", Tag.TAG_LIST)) {
            updateStrings(entity.getList("Tags", Tag.TAG_STRING), PreviousRelease::currentEntityTag);
        }
        if (entity.contains("NeoForgeData", Tag.TAG_COMPOUND)) {
            renameField(entity.getCompound("NeoForgeData"), PREFIX + "live_summons",
                    ProgrammableStaff.MODID + "_live_summons");
        }
        renameField(entity, "NoitaSparkVariant", "SparkVariant");
        if (entity.contains("recipeBook", Tag.TAG_COMPOUND)) {
            CompoundTag book = entity.getCompound("recipeBook");
            updateStrings(book.getList("recipes", Tag.TAG_STRING), PreviousRelease::currentId);
            updateStrings(book.getList("toBeDisplayed", Tag.TAG_STRING), PreviousRelease::currentId);
        }
    }

    private static String currentEntityTag(String tag) {
        String prefix = tag.startsWith(PREFIX) ? PREFIX : ProgrammableStaff.MODID + "_";
        if (!tag.startsWith(prefix)) return tag;
        String suffix = tag.substring(prefix.length());
        if (suffix.startsWith(PAYLOAD)) {
            String[] runes = suffix.substring(PAYLOAD.length()).split("\\|", -1);
            for (int i = 0; i < runes.length; i++) runes[i] = currentId(runes[i]);
            suffix = PAYLOAD + String.join("|", runes);
        }
        return ProgrammableStaff.MODID + "_" + suffix;
    }

    private static void renameField(CompoundTag data, String oldKey, String newKey) {
        Tag value = data.get(oldKey);
        if (value != null) {
            if (!data.contains(newKey)) data.put(newKey, value);
            data.remove(oldKey);
        }
    }

    private static void updateStrings(ListTag tags, UnaryOperator<String> migrate) {
        for (int i = 0; i < tags.size(); i++) {
            String value = tags.getString(i);
            String current = migrate.apply(value);
            if (!value.equals(current)) tags.set(i, StringTag.valueOf(current));
        }
    }
}
