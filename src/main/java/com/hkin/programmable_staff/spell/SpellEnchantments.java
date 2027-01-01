package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.hkin.programmable_staff.item.StaffEnchantments;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Snapshot at cast time, including carriers that release their spell after a hand swap. */
public record SpellEnchantments(boolean flame, int punch, int piercing, SpellDamage damage) {
    static final SpellEnchantments NONE = new SpellEnchantments(false, 0, 0, SpellDamage.NONE);
    private static final String FLAME = "programmable_staff_flame";
    private static final String PUNCH = "programmable_staff_punch_";
    private static final String PIERCE = "programmable_staff_pierce_level_";
    private static final String USED = "programmable_staff_pierces_used";

    static SpellEnchantments capture(ItemStack staff) {
        if (!staff.isEnchanted()) return NONE;
        return new SpellEnchantments(StaffEnchantments.level(staff, Enchantments.FLAME) > 0,
                StaffEnchantments.level(staff, Enchantments.PUNCH),
                StaffEnchantments.level(staff, Enchantments.PIERCING), SpellDamage.capture(staff));
    }

    void tag(Entity shot) {
        damage.tag(shot);
        if (flame) shot.addTag(FLAME);
        if (punch > 0) shot.addTag(PUNCH + punch);
        if (piercing > 0) shot.addTag(PIERCE + piercing);
    }

    public static boolean isImpactTag(String tag) {
        return tag.equals(FLAME) || tag.startsWith(PUNCH) || SpellDamage.isDamageTag(tag);
    }

    static SpellEnchantments read(Entity shot) {
        return new SpellEnchantments(shot.getTags().contains(FLAME), StaffCasting.intTagValue(shot, PUNCH, 0),
                StaffCasting.intTagValue(shot, PIERCE, 0), SpellDamage.read(shot));
    }

    // Vanilla arrows own their hit list. Supply only Piercing, since Power and Punch
    // are already handled for all spell damage and must not be applied twice.
    ItemStack arrowWeapon(Level level) {
        var weapon = new ItemStack(Items.STICK);
        if (piercing > 0) weapon.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.PIERCING), piercing);
        return weapon;
    }

    public static boolean passThrough(AbstractSpellProjectile shot) {
        if (!shot.usesDirectContact()) return false;
        int level = StaffCasting.intTagValue(shot, PIERCE, 0);
        if (level <= 0) return false;
        var data = shot.getPersistentData();
        int used = data.getInt(USED);
        if (used >= level) return false;
        data.putInt(USED, used + 1);
        return true;
    }

    public static void afterDamage(LivingDamageEvent.Post event) {
        Entity shot = event.getSource().getDirectEntity();
        if (!(shot instanceof Projectile || shot instanceof PrimedTnt) || event.getNewDamage() <= 0
                || !(shot.level() instanceof ServerLevel) || shot.getTags().contains(StaffCasting.TAG_HARMLESS)) return;
        var target = event.getEntity();
        if (target == event.getSource().getEntity() && StaffCasting.casterUuid(shot).isEmpty()) return;
        SpellDamage.afterProjectileHit(shot, target);
        boolean flame = shot.getTags().contains(FLAME);
        int punch = StaffCasting.intTagValue(shot, PUNCH, 0);
        if (!flame && punch == 0) return;
        Vec3 direction = event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
                ? target.position().subtract(shot.position()) : shot.getDeltaMovement();
        impact(target, direction, flame, punch);
    }

    void hitRay(LivingEntity target, Vec3 direction) {
        impact(target, direction, flame, punch);
    }

    private static void impact(LivingEntity target, Vec3 direction, boolean flame, int punch) {
        if (flame) target.igniteForSeconds(5);
        if (punch <= 0) return;
        double strength = .6 * punch * Math.max(0, 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        Vec3 push = direction.multiply(1, 0, 1).normalize().scale(strength);
        if (push.lengthSqr() > 0) {
            target.push(push.x, .1, push.z);
            target.hurtMarked = true;
        }
    }
}
