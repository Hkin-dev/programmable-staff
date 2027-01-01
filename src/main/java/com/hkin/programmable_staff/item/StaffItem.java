package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.event.StaffProgress;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.spell.TrueNames;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.ManaTide;
import com.hkin.programmable_staff.spell.ModifierRule;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.StaffTargeting;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.function.UnaryOperator;

public class StaffItem extends Item {
    private static final int MAX_USE_DURATION_TICKS = 72_000;

    /** Default to a hidden staff with a conventional icon and vanilla repair behaviour. */
    public record Traits(boolean showInCreative, @Nullable Item repairMaterial, UnaryOperator<String> thumbnail) {
        public static final Traits DEFAULT = new Traits(false, null, id -> id + "_thumbnail");
        public static final Traits NUMBERED = new Traits(false, null, id -> "material_staff/" + id);
    }

    private final StaffStats stats;
    private final Traits traits;

    public StaffItem(Properties properties, StaffStats stats) {
        this(properties, stats, Traits.DEFAULT);
    }

    public StaffItem(Properties properties, StaffStats stats, Traits traits) {
        super(properties.component(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY));
        this.stats = stats;
        this.traits = traits;
    }

    public boolean showInCreative() {
        return traits.showInCreative();
    }

    public ResourceLocation thumbnail() {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(this);
        return id.withPath("textures/item/" + traits.thumbnail().apply(id.getPath()) + ".png");
    }

    public StaffStats stats() {
        return stats;
    }

    public int maxMana(ItemStack stack) {
        return stats.maxMana() + Exploration.of(stack).manaDelta() + StaffEnchantments.manaBonus(stack);
    }

    public int slotCapacity(ItemStack stack) {
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        int upgrades = Math.clamp(data.upgradeCount(), 0, ContentRules.INSTANCE.maxUpgrades());
        return Math.max(stats.slots() + Exploration.of(stack).count() + upgrades, data.runes().size());
    }

    public static boolean isExhausted(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    // Anvils and old saves can omit trailing empty slots. Reverse digits count them.
    public List<ResourceLocation> physicalSlots(ItemStack stack, List<ResourceLocation> slots) {
        int capacity = slotCapacity(stack);
        if (capacity <= slots.size() || slots.stream().map(ModifierRuneItem::ruleOf)
                .noneMatch(rule -> rule != null && rule.directive() == ModifierRule.Directive.REVERSE_DIGIT)) {
            return slots;
        }
        var padded = new java.util.ArrayList<>(slots);
        while (padded.size() < capacity) padded.add(StaffData.EMPTY_SLOT);
        return List.copyOf(padded);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        Item material = traits.repairMaterial();
        return material != null ? repair.is(material) : super.isValidRepairItem(stack, repair);
    }

    public StaffData resolveData(ItemStack stack, Level level) {
        int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
        StaffData oldData = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        StaffData data = oldData.regeneratedTenths(gameTime, maxMana(stack), regenTenths(stack));
        if (!data.equals(oldData)) {
            stack.set(ModDataComponents.STAFF_DATA.get(), data);
        }
        return data;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!level.isClientSide()) {
            StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
            if (entity.tickCount % 10 == 0) StaffProgress.series(entity,"mana",StaffProgress.MANA,maxMana(stack));
            // A grindstone can lower capacity without touching the staff data component.
            int base = stats.maxMana() + Exploration.of(stack).manaDelta();
            if (data.isUninitialized() || (data.mana() > base && data.mana() > maxMana(stack))) {
                resolveData(stack, level);
            }
        }
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                if (!ManaTide.canOpenEditor(player)) {
                    player.displayClientMessage(Component.translatable("message.programmable_staff.mana_tide_required"), true);
                    return InteractionResultHolder.fail(stack);
                }
                resolveData(stack, level);
                int staffIndex = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40;
                player.openMenu(new SimpleMenuProvider(
                        (containerId, inventory, menuPlayer) -> new StaffEditMenu(containerId, inventory, stack, staffIndex),
                        stack.getHoverName()), buf -> {
                    ItemStack.STREAM_CODEC.encode(buf, stack);
                    buf.writeVarInt(staffIndex);
                });
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        if (!player.getAbilities().instabuild && isExhausted(stack)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("message.programmable_staff.staff_exhausted"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide()) {
            StaffData data = resolveData(stack, level);
            if (data.filledRuneCount() <= 0) {
                player.displayClientMessage(Component.translatable("message.programmable_staff.no_runes"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!StaffCasting.canStartCast(data)) {
                player.displayClientMessage(Component.translatable("message.programmable_staff.need_spell_rune"), true);
                return InteractionResultHolder.fail(stack);
            }
            int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
            boolean auto = isAutomatic(stack);
            if (!auto && !player.getAbilities().instabuild && data.cooldownUntilTick() > gameTime) {
                int remainingTicks = data.cooldownUntilTick() - gameTime;
                player.displayClientMessage(Component.translatable("message.programmable_staff.staff_on_cooldown", seconds(remainingTicks)), true);
                return InteractionResultHolder.fail(stack);
            }
            int manaCost = StaffCasting.getManaCost(data);
            int spendable = auto ? maxMana(stack) : data.mana();
            if (!player.getAbilities().instabuild && !TrueNames.active(stack) && manaCost > spendable
                    && manaCost - spendable > StaffArcana.bloodReserve(stack, player)) {
                player.displayClientMessage(Component.translatable(
                        "message.programmable_staff.not_enough_mana", data.mana(), manaCost), true);
                return InteractionResultHolder.fail(stack);
            }
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MAX_USE_DURATION_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // Mana regeneration and cooldown updates must not repeatedly lower the held staff.
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (level.isClientSide() || !(livingEntity instanceof Player player) || isAutomatic(stack)) {
            return;
        }

        if (!player.getAbilities().instabuild && isExhausted(stack)) return;
        StaffData data = resolveData(stack, level);
        int usedTicks = getUseDuration(stack, livingEntity) - timeLeft;
        if (usedTicks < chantDurationTicks(stack)) {
            return;
        }

        int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
        if (!player.getAbilities().instabuild && data.cooldownUntilTick() > gameTime) {
            int remainingTicks = data.cooldownUntilTick() - gameTime;
            player.displayClientMessage(Component.translatable(
                    "message.programmable_staff.staff_on_cooldown", seconds(remainingTicks)), true);
            return;
        }

        cast(level, player, stack, data);
    }

    private void cast(Level level, Player player, ItemStack stack, StaffData data) {
        Vec3 viewDirection = player.getViewVector(1.0F);
        var profile = StaffTargeting.resolveProfile(data.runes(),stack);
        var targetSelection = new StaffTargeting.TargetSelection(profile, StaffTargeting.findAssistedTargets(player,profile,viewDirection));
        StaffCasting.performCast(level, player, player.getUsedItemHand(), stack, data, data.runes(),
                stats.cooldownSeconds() * 20, stats.castLimit(), viewDirection,
                targetSelection.aims(player), targetSelection.profile().castRange());
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int remainingUseDuration) {
        if (!(level instanceof ServerLevel)) {
            return;
        }

        int usedTicks = getUseDuration(stack, livingEntity) - remainingUseDuration;
        int requiredTicks = chantDurationTicks(stack);
        if (usedTicks <= 0) {
            return;
        }

        if (isAutomatic(stack) && livingEntity instanceof Player player) {
            if (!player.getAbilities().instabuild && isExhausted(stack)) {
                player.stopUsingItem();
                return;
            }
            if (activeChantTicks(player, stack, usedTicks) >= requiredTicks) {
                StaffData ready = resolveData(stack, level);
                cast(level, player, stack, ready);
                // A rejected cast (e.g. an existing large spell) must not retry every tick.
                if (ready.equals(stack.get(ModDataComponents.STAFF_DATA.get()))
                        || !StaffCasting.canStartCast(stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY))
                        || (!player.getAbilities().instabuild && isExhausted(stack))) {
                    player.stopUsingItem();
                }
            }
            return;
        }

        if (usedTicks == requiredTicks && !StaffCasting.isSilentCast(
                stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY).runes())) {
            Vec3 focus = chantFocus(livingEntity);
            level.playSound(null, focus.x, focus.y, focus.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.35F);
        }
    }

    public static boolean isAutomatic(ItemStack stack) {
        var settings = TrueNames.edits(stack);
        int slot = 0;
        for (var id : stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY).runes()) {
            var rule = ModifierRuneItem.ruleOf(id);
            if (rule != null && rule.directive() == com.hkin.programmable_staff.spell.ModifierRule.Directive.AUTO
                    && TrueNames.enabled(TrueNames.at(settings,slot))) return true;
            slot++;
        }
        return false;
    }

    private int regenTenths(ItemStack stack) {
        return StaffEnchantments.regenTenths(stack, stats.manaRegenPerSecond() + Exploration.of(stack).regenDelta());
    }

    // Derive the same cycle on both sides without resetting the held-use action or
    // committing fractional mana gains on every tick. A successful cast resets lastRegenTick.
    public int activeChantTicks(LivingEntity holder, ItemStack stack, int heldTicks) {
        if (!isAutomatic(stack)) return heldTicks;
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        long ready = data.lastRegenTick();
        if (!(holder instanceof Player p && p.getAbilities().instabuild)) {
            int missing = TrueNames.active(stack) ? 0 : StaffCasting.getManaCost(data) - data.mana();
            if (missing > 0) missing -= StaffArcana.bloodReserve(stack, holder);
            if (missing > 0) {
                int rate = regenTenths(stack);
                if (rate <= 0) return 0;
                ready += (missing * 200L + rate - 1) / rate;
            }
            ready = Math.max(ready, data.cooldownUntilTick());
        }
        return (int) Math.max(0L, Math.min(heldTicks, holder.level().getGameTime() - ready));
    }

    public String baseCooldownSeconds(ItemStack stack) {
        return seconds(StaffEnchantments.cooldownTicks(stack, stats.cooldownSeconds() * 20));
    }

    private static String seconds(int ticks) {
        return java.math.BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
    }

    public int chantDurationTicks(ItemStack stack) {
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        return StaffEnchantments.chantTicks(stack, StaffCasting.getChantTicks(data.runes(), stats.castSpeed(),stack));
    }

    private static Vec3 chantFocus(LivingEntity livingEntity) {
        Vec3 view = livingEntity.getViewVector(1.0F).normalize();
        Vec3 right = new Vec3(-view.z, 0.0D, view.x);
        if (right.lengthSqr() > 1.0E-6D) {
            right = right.normalize();
        }
        boolean main = livingEntity.getUsedItemHand() == InteractionHand.MAIN_HAND;
        boolean rightMain = livingEntity.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        double handSide = main == rightMain ? 0.32D : -0.32D;
        return livingEntity.getEyePosition(1.0F)
                .add(view.scale(0.65D))
                .add(right.scale(handSide))
                .add(0.0D, -0.28D, 0.0D);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        ToolRuneResolver.MiningSelection selection = ToolRuneResolver.selectMiningTool(stack, state);
        return selection != null ? selection.speed() : super.getDestroySpeed(stack, state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        ToolRuneResolver.MiningSelection selection = ToolRuneResolver.selectMiningTool(stack, state);
        return selection != null ? selection.correctForDrops() : super.isCorrectToolForDrops(stack, state);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miningEntity) {
        ToolRuneResolver.MiningSelection selection = ToolRuneResolver.selectMiningTool(stack, state);
        if (selection == null) {
            return super.mineBlock(stack, level, state, pos, miningEntity);
        }
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) != 0.0F) {
            StaffProgress.mined(miningEntity,stack,state,selection.rune());
            stack.hurtAndBreak(selection.wear(), miningEntity, EquipmentSlot.MAINHAND);
        }
        return true;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        var melee = ToolRuneResolver.melee(stack);
        return melee != null
                ? melee.attributes()
                : super.getDefaultAttributeModifiers(stack);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        var melee = ToolRuneResolver.melee(stack);
        if (melee == null) {
            return super.hurtEnemy(stack, target, attacker);
        }
        StaffProgress.tool(attacker,stack,16);
        stack.hurtAndBreak(melee.wear(), attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        appendExperimentalWarnings(data, tooltip);
        if (StaffCasting.hasZeta(data.runes())) tooltip.add(ModifierRuneItem.zetaWarning());

        int capacity = maxMana(stack);
        int bonus = StaffEnchantments.manaBonus(stack);
        int current = data.isUninitialized() ? capacity : Math.min(data.mana(), capacity);
        var mana = ItemTooltip.line("summary.mana").append(ItemTooltip.number(TrueNames.active(stack) ? "∞" : current + " / " + capacity));
        if (TrueNames.active(stack)) mana.append(Component.literal("  ")).append(Component.translatable("item.programmable_staff.philosophers_stone").withStyle(ChatFormatting.LIGHT_PURPLE));
        else if (bonus > 0) mana.append(ItemTooltip.number(" (+" + bonus + ")"));
        tooltip.add(mana);
        if (TrueNames.active(stack)) tooltip.add(Component.translatable("opus.programmable_staff.edit").withStyle(ChatFormatting.GOLD));
        int limit = StaffEnchantments.castLimit(stack, stats.castLimit());
        var count = ItemTooltip.line("summary.cast_limit", ItemTooltip.number(limit));
        if (limit > stats.castLimit()) count.append(ItemTooltip.number(" (+" + (limit - stats.castLimit()) + ")"));
        tooltip.add(ItemTooltip.line(stats.shuffleRunes() ? "summary.cast_order.shuffled" : "summary.cast_order.ordered"));
        tooltip.add(count);
        var roll = Exploration.of(stack);
        if (roll.count() > 0) {
            tooltip.add(ItemTooltip.line("exploration", slotCapacity(stack) - roll.count(), roll.count()));
            for (int i = 0; i < data.runes().size(); i++) {
                if (roll.fixed(i)) {
                    tooltip.add(Component.literal("  " + (i + 1) + " · ")
                            .append(BuiltInRegistries.ITEM.get(data.runes().get(i)).getDescription())
                            .withStyle(ChatFormatting.GOLD));
                }
            }
        }
        if (stack.isDamaged()) {
            int remainingDurability = Math.max(0, stack.getMaxDamage() - 1 - stack.getDamageValue());
            tooltip.add(ItemTooltip.line("summary.durability")
                    .append(Component.literal(remainingDurability + " / " + stack.getMaxDamage())
                            .withStyle(ChatFormatting.YELLOW)));
        }

        if (!ItemTooltip.expanded()) {
            tooltip.add(ItemTooltip.hint());
            return;
        }

        appendTiming(stack, tooltip);
        int power = StaffEnchantments.level(stack, Enchantments.POWER);
        if (StaffEnchantments.preservesRunes(stack)) {
            tooltip.add(ItemTooltip.line("summary.infinity"));
        }
        if (power > 0) {
            tooltip.add(ItemTooltip.line("summary.enchanted",
                    ItemTooltip.number(StaffCasting.getManaCost(data)), ItemTooltip.number(power * 10)));
        }
        for (var enchantment : stack.getTagEnchantments().keySet()) {
            if (!StaffArcana.disabled(enchantment) && !StaffEnchantments.active(stack, enchantment)) {
                var label = enchantment.value().description();
                tooltip.add(enchantment.is(Enchantments.VANISHING_CURSE)
                        ? label.copy().withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.STRIKETHROUGH)
                        : Component.translatable("tooltip.programmable_staff.summary.dormant", label)
                                .withColor(ItemTooltip.MUTED));
            }
        }
        for (var key : StaffArcana.ALL) {
            int rank = StaffEnchantments.level(stack, key);
            if (rank > 0) {
                tooltip.add(Component.translatable("tooltip.programmable_staff.arcana." + key.location().getPath(),
                        rank * 10, rank * 20, rank * 5).withStyle(ChatFormatting.GRAY));
            }
        }
        if (data.upgradeCount() > 0) {
            tooltip.add(ItemTooltip.line("upgrades", ItemTooltip.number(data.upgradeCount() + "/" + ContentRules.INSTANCE.maxUpgrades())));
        }
    }

    public void appendTiming(ItemStack stack, List<Component> tooltip) {
        String regen = java.math.BigDecimal.valueOf(regenTenths(stack), 1).stripTrailingZeros().toPlainString();
        tooltip.add(Component.empty());
        if (!TrueNames.active(stack)) tooltip.add(ItemTooltip.line("summary.regen", ItemTooltip.number(regen)));
        tooltip.add(ItemTooltip.line("summary.cooldown", ItemTooltip.number(baseCooldownSeconds(stack))));
        tooltip.add(ItemTooltip.line("summary.chant", ItemTooltip.number(seconds(chantDurationTicks(stack)))));
    }

    private static void appendExperimentalWarnings(StaffData data, List<Component> tooltip) {
        var seen = new HashSet<SpellRuneItem>();
        for (ResourceLocation id : data.runes()) {
            if (StaffData.isEmptySlot(id) || !(BuiltInRegistries.ITEM.get(id) instanceof SpellRuneItem spell)
                    || !spell.isExperimental() || !seen.add(spell)) continue;
            if (seen.size() == 1) tooltip.add(SpellRuneItem.experimentalLabel());
            tooltip.add(Component.translatable(spell.getDescriptionId()).withStyle(ChatFormatting.GRAY));
            tooltip.add(spell.riskWarning());
        }
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility action) {
        if (action == ItemAbilities.SWORD_SWEEP) return ToolRuneResolver.strongestSword(stack) != null;
        return super.canPerformAction(stack, action);
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return StaffEnchantments.active(stack, enchantment) ? super.getEnchantmentLevel(stack, enchantment) : 0;
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        return StaffEnchantments.activeEnchantments(stack);
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return StaffEnchantments.supports(stack, enchantment) || super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return StaffEnchantments.supports(stack, enchantment) || super.isPrimaryItemFor(stack, enchantment);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return !stack.isEnchanted();
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 15;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return stats.durability();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.isDamaged();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f - (float) stack.getDamageValue() * 13.0f / getMaxDamage(stack));
    }

    public record StaffStats(int maxMana, int manaRegenPerSecond, int cooldownSeconds, int slots,
                             int durability, int castLimit, double castSpeed,
                             boolean shuffleRunes, String roleTranslationKey) {
    }
}
