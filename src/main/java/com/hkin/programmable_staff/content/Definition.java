package com.hkin.programmable_staff.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredItem;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Single-use cursor over a packaged definition. No JSON work is done on the game tick. */
public final class Definition {
    private final String path;
    private final JsonObject fields;

    private Definition(String path, JsonElement value) {
        this.path = path;
        if (!value.isJsonObject()) throw error("Expected an object");
        fields = value.getAsJsonObject();
    }

    private static JsonElement load(String file) {
        String path = "/" + ProgrammableStaff.MODID + "/content/" + file + ".json";
        try (var in = Definition.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalArgumentException("Missing resource");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot read " + path, e);
        }
    }

    public static Definition file(String name) { return new Definition(name + ".json", load(name)); }

    public static List<Definition> entries(String name) {
        return rows(name + ".json", load(name));
    }

    private static List<Definition> rows(String path, JsonElement element) {
        if (!element.isJsonArray()) throw new IllegalArgumentException(path + " must be an array");
        List<Definition> result = new ArrayList<>();
        for (var value : element.getAsJsonArray()) {
            result.add(new Definition(path + "[" + result.size() + "]", value));
        }
        return result;
    }

    public IllegalArgumentException error(String message) {
        return new IllegalArgumentException(path + ": " + message);
    }

    public Set<String> keys() { return new LinkedHashSet<>(fields.keySet()); }
    public boolean has(String name) { return fields.has(name); }
    private JsonElement take(String name) {
        var value = fields.remove(name);
        if (value == null || value.isJsonNull()) throw error("Missing " + name);
        return value;
    }
    public void finish() {
        if (!fields.keySet().isEmpty()) throw error("Unexpected fields " + fields.keySet());
    }

    public Definition child(String name) { return new Definition(path + "." + name, take(name)); }
    public List<Definition> list(String name) { return rows(path + "." + name, take(name)); }

    public List<String> strings(String name) {
        var array = take(name);
        if (!array.isJsonArray()) throw error("Expected array at " + name);
        var result = new ArrayList<String>();
        for (var value : array.getAsJsonArray()) result.add(readText(value, name));
        return List.copyOf(result);
    }
    private String readText(JsonElement value, String name) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isEmpty())
            throw error("Expected string at " + name);
        return value.getAsString();
    }
    public String text(String name) { return readText(take(name), name); }
    public String text(String name, String fallback) { return has(name) ? text(name) : fallback; }

    public boolean flag(String name) {
        var value = take(name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw error("Expected boolean at " + name);
        return value.getAsBoolean();
    }
    public boolean flag(String name, boolean fallback) { return has(name) ? flag(name) : fallback; }

    public double number(String name) {
        double result = peekNumber(name);
        fields.remove(name);
        return result;
    }
    public double peekNumber(String name) {
        var value = fields.get(name);
        if (value == null) throw error("Missing numeric field " + name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() || !Float.isFinite(value.getAsFloat()))
            throw error("Expected finite number at " + name);
        return value.getAsDouble();
    }
    public int integer(String name) {
        double value = number(name);
        if (value != (int) value) throw error("Expected integer at " + name);
        return (int) value;
    }
    public int integer(String name, int fallback) { return has(name) ? integer(name) : fallback; }
    public int positive(String name) {
        int value = integer(name);
        if (value < 1) throw error(name + " must be positive");
        return value;
    }
    public <T extends Enum<T>> T choice(String name, Class<T> type) {
        String value = text(name);
        try { return Enum.valueOf(type, value.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw error("Unknown " + name + " " + value); }
    }
    public Rarity rarity() { return choice("rarity", Rarity.class); }

    public Item vanilla(String key) { return vanillaItem(text(key)); }
    private Item vanillaItem(String name) {
        var id = ResourceLocation.parse(name);
        if (!id.getNamespace().equals("minecraft")) throw error("Expected vanilla item " + id);
        return BuiltInRegistries.ITEM.getOptional(id).filter(item -> item != Items.AIR)
                .orElseThrow(() -> error("Unknown item " + id));
    }

    private static final Map<String, String> REFERENCES = new LinkedHashMap<>();

    public static void checkReferences() {
        REFERENCES.forEach((id, source) -> {
            try { com.hkin.programmable_staff.item.ModItems.ref(id); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException(source + ": " + e.getMessage(), e); }
        });
        REFERENCES.clear();
    }

    public ItemLike ingredient(String value) {
        var id = ResourceLocation.parse(value);
        if (id.getNamespace().equals(ProgrammableStaff.MODID)) {
            REFERENCES.putIfAbsent(id.getPath(), path);
            return DeferredItem.createItem(id);
        }
        return vanillaItem(value);
    }
}
