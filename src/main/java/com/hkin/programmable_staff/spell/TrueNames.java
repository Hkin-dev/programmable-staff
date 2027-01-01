package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.alchemy.OpusItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.List;
import java.util.function.Consumer;

/** Staff data holds only touched physical slots. Expanded reads are snapshotted at cast time. */
public final class TrueNames {
    private TrueNames() {}
    private static final String STONE="opus_stone", NAMES="opus_names", NAME="opus_name",
            GRAVITY="programmable_staff_inscribed_gravity", PAYLOAD="programmable_staff_inscriptions";

    private static CustomData data(ItemStack item) {
        return item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
    }
    private static void change(ItemStack stack,Consumer<CompoundTag> fn) {
        var n=data(stack).copyTag();
        fn.accept(n);
        if (n.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA,CustomData.of(n));
    }
    public static boolean active(ItemStack staff) { return data(staff).contains(STONE); }
    public static ItemStack socket(Player player,ItemStack staff,ItemStack cursor) {
        if (!active(staff) && cursor.is(OpusItems.STONE.get()) && cursor.getCount()==1) {
            change(staff,n->n.put(STONE,cursor.save(player.registryAccess())));
            return ItemStack.EMPTY;
        }
        if (active(staff) && cursor.isEmpty()) {
            var out=ItemStack.parseOptional(player.registryAccess(),data(staff).copyTag().getCompound(STONE));
            if (out.is(OpusItems.STONE.get())) {
                change(staff,n->n.remove(STONE));
                return out;
            }
        }
        return cursor;
    }
    public static CompoundTag slots(ItemStack staff) {
        var table = data(staff).copyTag().getCompound(NAMES);
        if (table.isEmpty()) return table;
        var ids = staff.getOrDefault(com.hkin.programmable_staff.component.ModDataComponents.STAFF_DATA.get(),
                com.hkin.programmable_staff.component.StaffData.EMPTY).runes();
        var result = new CompoundTag();
        for (int slot=0; slot<ids.size(); slot++) {
            var raw = table.getCompound(""+slot);
            if (raw.isEmpty()) continue;
            var item = com.hkin.programmable_staff.item.RuneItem.find(ids.get(slot));
            if (item==null) continue;
            var clean = new CompoundTag();
            for (var f : RuneFields.fields(item)) {
                if (!raw.contains(f.key,Tag.TAG_INT)) continue;
                int value = raw.getInt(f.key);
                if (value>=f.min && value<=f.max && value!=f.initial) clean.putInt(f.key,value);
            }
            if (!clean.isEmpty()) result.put(""+slot,clean);
        }
        return result;
    }
    public static CompoundTag name(ItemStack rune) { return data(rune).copyTag().getCompound(NAME); }
    public static void setName(ItemStack rune,CompoundTag fields) {
        change(rune,n->{ if (fields.isEmpty()) n.remove(NAME); else n.put(NAME,fields); });
    }
    public static void save(ItemStack staff, CompoundTag table) {
        if (table.isEmpty() && !data(staff).contains(NAMES)) return;
        change(staff,n->{ if (table.isEmpty()) n.remove(NAMES); else n.put(NAMES,table); });
    }
    static void consumed(ItemStack staff,List<ResourceLocation> remaining) {
        if (!data(staff).contains(NAMES)) return;
        var tag=slots(staff);
        for (int i=0;i<remaining.size();i++)
            if (com.hkin.programmable_staff.component.StaffData.isEmptySlot(remaining.get(i))) tag.remove(""+i);
        save(staff,tag);
    }

    public record Field(String key,int min,int max,int step,int scale,int initial) {
        public int value(CompoundTag t) { return t.contains(key,Tag.TAG_INT)?Math.clamp(t.getInt(key),min,max):initial; }
        public String format(int v) { return java.math.BigDecimal.valueOf(v).divide(java.math.BigDecimal.valueOf(scale)).stripTrailingZeros().toPlainString(); }
    }
    public static List<Field> fields(ItemStack rune) { return RuneFields.fields(rune.getItem()); }

    static List<Field> original(ItemStack rune) {
        if (rune.getItem() instanceof SpellRuneItem spell && spell.available()) {
            var def=spell.definition();
            var spread=new Field("spread",0,300,5,10,(int)Math.round(def.spreadModifier()*50));
            if (def.field()!=null) return List.of();
            if ("lightsaber".equals(def.kind()) || "spark".equals(def.kind()) && !spell.isTrigger()) return List.of(spread);
            int gravity=switch (def.kind()) {
                case "icicle" -> 6;
                case "saw_blade","spark" -> 30;
                case "arrow","magic_arrow" -> 50;
                case "tnt" -> 40;
                default -> 0;
            };
            return List.of(new Field("speed",0,400,5,100,(int)Math.round(def.speed()*100)),
                    new Field("gravity",-100,100,2,1000,gravity),
                    new Field("life",10,72000,5,1,def.lifetimeTicks()),spread);
        }
        if (rune.getItem() instanceof ModifierRuneItem mod) {
            Field f=switch (mod.getModifierType()) {
                case "speed_boost" -> new Field("boost",-400,400,5,100,25);
                case "speed_reduce" -> new Field("boost",-400,400,5,100,-20);
                case "lifetime_extend" -> new Field("extend",0,100,1,1,1);
                case "lifetime_reduce" -> new Field("offset",-72000,0,10,1,-1200);
                case "damage_boost" -> new Field("damage",0,200,5,10,20);
                case "cooldown_reduce" -> new Field("cooldown",0,200,1,1,20);
                case "persistent" -> new Field("duration",0,72000,20,1,1200);
                case "gravity","no_gravity" -> new Field("gravity",-100,100,2,1000,
                        mod.getModifierType().equals("gravity")?20:0);
                default -> null;
            };
            if (f!=null) return List.of(f);
        }
        return List.of();
    }
    public static int absolute(int slot,int row,int value) {
        // Legacy helpers retain their four-row layout. New screens use the named payload.
        if (slot < 0 || row < 0 || row >= 4 || value < -80000 || value >= 120000) return -1;
        return 1_000_000+(slot*4+row)*200_000+value+80_000;
    }
    public static boolean input(ItemStack rune,int row,int value) {
        var fields=fields(rune);
        if (row<0 || row>=fields.size()) return false;
        var f=fields.get(row);
        if (value<f.min || value>f.max) return false;
        var t=name(rune);
        if (value==f.initial) t.remove(f.key); else t.putInt(f.key,value);
        setName(rune,t);
        return true;
    }
    public static boolean edit(ItemStack rune,int row,int op) {
        var fields=fields(rune);
        if (row<0 || row>=fields.size() || op<0 || op>4) return false;
        var f=fields.get(row);
        var t=name(rune);
        int delta=switch (op) { case 0 -> -10; case 1 -> -1; case 3 -> 1; case 4 -> 10; default -> 0; };
        int next=op==2?f.initial:Math.clamp(f.value(t)+delta*f.step,f.min,f.max);
        return input(rune,row,next);
    }

    static CompoundTag expand(ItemStack staff,List<Integer> sources) {
        if (sources==null) return null;
        var table=slots(staff);
        if (table.isEmpty()) return null;
        var out=new CompoundTag();
        for (int i=0;i<sources.size();i++) {
            var name=table.getCompound(""+sources.get(i));
            if (!name.isEmpty()) out.put(""+i,name);
        }
        return out;
    }
    static void pack(Entity shot,StaffCasting.CastState state) {
        if (state.names==null || state.payloadRunes.isEmpty()) return;
        var tag=new CompoundTag();
        for (int i=0;i<state.payloadRunes.size();i++) {
            var name=state.names.getCompound(""+(state.payloadStart+i));
            if (!name.isEmpty()) tag.put(""+i,name);
        }
        if (!tag.isEmpty()) shot.getPersistentData().put(PAYLOAD,tag);
    }
    static CompoundTag unpack(Entity shot) {
        var tag=shot.getPersistentData();
        return tag.contains(PAYLOAD)?tag.getCompound(PAYLOAD):null;
    }

    public static int get(CompoundTag tag, String key, int fallback) {
        return tag != null && tag.contains(key, Tag.TAG_INT) ? tag.getInt(key) : fallback;
    }
    public static CompoundTag edits(ItemStack stack) {
        return active(stack) && data(stack).contains(NAMES) ? slots(stack) : null;
    }
    public static CompoundTag at(CompoundTag table, int slot) {
        return table != null && table.contains("" + slot) ? table.getCompound("" + slot) : null;
    }
    public static boolean enabled(CompoundTag name) { return get(name, "enabled", 1) != 0; }

    private static final String SHOT = "programmable_staff:shot_settings";
    public static CompoundTag snapshot(Entity entity) {
        return entity.getPersistentData().getCompound(SHOT);
    }
    public static int param(Entity entity, String key, int fallback) {
        var root = entity.getPersistentData();
        return root.contains(SHOT) ? get(root.getCompound(SHOT), key, fallback) : fallback;
    }
    public static void attach(Entity entity, CompoundTag tag) {
        if (tag != null && !tag.isEmpty()) entity.getPersistentData().put(SHOT,tag.copy());
    }
    static void snapshot(Entity shot, StaffCasting.CastState state, StaffCasting.ProjectileDef def) {
        CompoundTag tag = state.options.copy();
        if (def.edits() != null) tag.merge(def.edits());
        if (state.periodSettings != null && def.mode() == StaffCasting.TriggerMode.PERIODIC)
            tag.merge(state.periodSettings);
        attach(shot, tag);
    }
    static void inherit(Entity shot, StaffCasting.CastState state) {
        var src = snapshot(shot);
        for (String key : src.getAllKeys()) {
            if (key.startsWith("status/") || switch (key) {
                case "repelRadius", "repelForce", "eatRadius", "burnTime", "boltChance", "phaseLimit", "pierceLimit",
                     "xpRate", "keepLoot", "landing", "landRadius", "cleanse", "glow", "sparks" -> true;
                default -> false;
            }) state.options.put(key, src.get(key).copy());
        }
    }

    // Apply numeric overrides instead of adding both the original and the new amount.
    static boolean modify(StaffCasting.CastState state, ModifierRuneItem mod, CompoundTag name) {
        var rule = mod.rule();
        if (rule.effectLabel() != null) {
            int index = state.statusEffects.size();
            rule.action().accept(state);
            if (state.statusEffects.size() > index) {
                String effect = state.statusEffects.get(index);
                String key = "status/" + effect;
                if (state.options.contains(key) || name != null && !name.isEmpty()) {
                    var list = state.options.getList(key, Tag.TAG_COMPOUND);
                    if (list.isEmpty()) {
                        for (int i=0; i<index; i++) if (state.statusEffects.get(i).equals(effect)) list.add(new CompoundTag());
                    }
                    list.add(name == null ? new CompoundTag() : name.copy());
                    state.options.put(key,list);
                }
            }
            return true;
        }
        if (name == null || name.isEmpty()) return false;
        var fields = fields(mod.getDefaultInstance());
        if (fields.isEmpty()) return false;
        Field f = fields.getFirst();
        int v = f.value(name);
        switch (f.key) {
            case "manaBack" -> state.storedMana += v;
            case "homing" -> state.homingRange = Math.max(state.homingRange, v);
            case "orbit" -> { state.orbit = true; state.orbitRange = Math.max(state.orbitRange, v); }
            case "pickup" -> { state.delegate = true; state.delegateRange = Math.max(state.delegateRange, v); }
            case "amp" -> state.effectAmp += v;
            case "split" -> {
                if (v >= state.split) {
                    state.pattern = get(name, "pattern", 0);
                    state.split = v;
                }
            }
            case "boost" -> state.speedBoost += v / 100.;
            case "damage" -> state.damageBoost += v / 10f;
            case "extend" -> state.lifetimeExtensions += v;
            case "offset" -> state.lifetimeOffsetTicks += v;
            case "cooldown" -> state.cooldownReduceTicks += v;
            case "duration" -> state.effectDurationTicks += v;
            case "gravity" -> {
                if (!name.contains(f.key)) return false;
                state.gravity = false; state.noGravity = false; state.gravityOverride = v;
            }
            default -> {
                if (rule.directive() == ModifierRule.Directive.APPLY) {
                    for (var field : fields) {
                        if (!field.key.equals("enabled") && !field.key.equals("chant") && name.contains(field.key))
                            state.options.putInt(field.key, field.value(name));
                    }
                }
                return false;
            }
        }
        return true;
    }

    static StaffCasting.ProjectileDef apply(StaffCasting.ProjectileDef d, CompoundTag t) {
        if (t == null || t.isEmpty()) return d;
        float power = t.contains("power") ? Math.clamp(t.getInt("power"),0,100) : d.damage();
        float impact = d.extraImpactDamage() > 0 && t.contains("power") ? power : d.extraImpactDamage();
        return new StaffCasting.ProjectileDef(d.kind(), d.mode(), power,
                t.contains("speed") ? Math.clamp(t.getInt("speed"),0,400)/100. : d.speed(),
                t.contains("life") ? Math.clamp(t.getInt("life"),d.kind().equals("lightsaber") ? 1 : 10,72000) : d.lifetimeTicks(),
                t.contains("spread") ? Math.clamp(t.getInt("spread"),0,300)/50. : d.spreadModifier(),
                impact,d.radius(),d.shot(),d.periodic(),d.field(),d.creature(),d.ritual(),
                t.contains("gravity") ? Integer.valueOf(Math.clamp(t.getInt("gravity"),-100,100)) : d.gravityOverride(), t.copy());
    }

    static void gravity(Entity shot,StaffCasting.CastState state,StaffCasting.ProjectileDef def) {
        Integer g=def.gravityOverride()!=null?def.gravityOverride():state.gravityOverride;
        if (g==null) return;
        shot.setNoGravity(true);
        shot.removeTag(StaffCasting.TAG_GRAVITY);
        shot.addTag(GRAVITY);
        shot.getPersistentData().putInt(GRAVITY,g);
    }
    public static void accelerate(Entity e) {
        if (!e.isNoGravity() || !e.isAlive() || !e.getTags().contains(GRAVITY)) return;
        int g=e.getPersistentData().getInt(GRAVITY);
        if (g!=0 && !e.onGround()) {
            e.setDeltaMovement(e.getDeltaMovement().add(0,-g/1000.,0));
            e.hasImpulse=true;
        }
    }
}
