package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.StaffTargeting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public class StaffItem extends Item {
    private static final int RUNES_PER_CHAIN_LINE = 4;
    private static final int MAX_USE_DURATION_TICKS = 72_000;

    private final StaffStats stats;

    public StaffItem(Properties properties, StaffStats stats) {
        super(properties.component(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY));
        this.stats = stats;
    }

    public StaffStats stats() {
        return stats;
    }

    public int slotCapacity(ItemStack stack) {
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        return Math.max(stats.slots() + Math.max(0, Math.min(7, data.upgradeCount())), data.runes().size());
    }

    public static boolean isExhausted(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        if (this == ModItems.APPRENTICE_STAFF.get()) return repair.is(Items.COPPER_INGOT);
        if (this == ModItems.SORCERER_STAFF.get()) return repair.is(Items.AMETHYST_SHARD);
        if (this == ModItems.EXPERT_STAFF.get()) return repair.is(Items.QUARTZ);
        if (this == ModItems.MASTER_STAFF.get()) return repair.is(Items.BLAZE_ROD);
        return super.isValidRepairItem(stack, repair);
    }

    public StaffData resolveData(ItemStack stack, Level level) {
        int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
        StaffData oldData = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY)
                .regenerated(gameTime, stats.maxMana(), stats.manaRegenPerSecond());
        if (!data.equals(oldData)) {
            stack.set(ModDataComponents.STAFF_DATA.get(), data);
        }
        return data;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!level.isClientSide() && stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY).isUninitialized()) {
            resolveData(stack, level);
        }
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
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
            if (!StaffCasting.hasSpellRune(data)) {
                player.displayClientMessage(Component.translatable("message.programmable_staff.need_spell_rune"), true);
                return InteractionResultHolder.fail(stack);
            }
            int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
            if (!player.getAbilities().instabuild && data.cooldownUntilTick() > gameTime) {
                int remainingTicks = data.cooldownUntilTick() - gameTime;
                player.displayClientMessage(Component.translatable("message.programmable_staff.staff_on_cooldown", (remainingTicks + 19) / 20), true);
                return InteractionResultHolder.fail(stack);
            }
            int manaCost = Math.max(0, StaffCasting.getManaCost(data));
            if (!player.getAbilities().instabuild && data.mana() < manaCost) {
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
        if (level.isClientSide() || !(livingEntity instanceof Player player)) {
            return;
        }

        if (!player.getAbilities().instabuild && isExhausted(stack)) return;
        StaffData data = resolveData(stack, level);
        int usedTicks = getUseDuration(stack, livingEntity) - timeLeft;
        if (usedTicks < StaffCasting.getChantTicks(data, stats.castSpeed())) {
            return;
        }

        int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
        if (!player.getAbilities().instabuild && data.cooldownUntilTick() > gameTime) {
            int remainingTicks = data.cooldownUntilTick() - gameTime;
            player.displayClientMessage(Component.translatable(
                    "message.programmable_staff.staff_on_cooldown", (remainingTicks + 19) / 20), true);
            return;
        }

        List<ResourceLocation> runeProgram = stats.shuffleRunes()
                ? shuffledRuneProgram(data.runes(), level)
                : data.runes();
        Vec3 viewDirection = player.getViewVector(1.0F);
        StaffTargeting.TargetSelection targetSelection = StaffTargeting.selectTargets(player, data, viewDirection);
        StaffCasting.performCast(level, player, player.getUsedItemHand(), stack, data, runeProgram,
                stats.cooldownSeconds() * 20, stats.castLimit(), viewDirection,
                targetSelection.directions(player), targetSelection.profile().castRange());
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

        if (usedTicks == requiredTicks && !StaffCasting.isSilentSupernova(
                stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY).runes())) {
            Vec3 focus = chantFocus(livingEntity);
            level.playSound(null, focus.x, focus.y, focus.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.35F);
        }
    }

    public int chantDurationTicks(ItemStack stack) {
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        return StaffCasting.getChantTicks(data, stats.castSpeed());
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
            stack.hurtAndBreak(1, miningEntity, EquipmentSlot.MAINHAND);
        }
        return true;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        ToolRuneItem swordRune = ToolRuneResolver.strongestSword(stack);
        return swordRune != null
                ? swordRune.referenceAttributeModifiers()
                : super.getDefaultAttributeModifiers(stack);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (ToolRuneResolver.strongestSword(stack) == null) {
            return super.hurtEnemy(stack, target, attacker);
        }
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        appendExperimentalWarnings(data, tooltip);
        tooltip.add(Component.translatable("tooltip.programmable_staff.summary.mana")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(Math.max(0, data.mana()) + " / " + stats.maxMana())
                        .withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.translatable("tooltip.programmable_staff.summary.regen", stats.manaRegenPerSecond())
                .withStyle(ChatFormatting.GREEN)
                .append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable("tooltip.programmable_staff.summary.cooldown", stats.cooldownSeconds())
                        .withStyle(ChatFormatting.GOLD)));
        tooltip.add(Component.translatable("tooltip.programmable_staff.summary.chant",
                        String.format(Locale.ROOT, "%.2f", chantDurationTicks(stack) / 20.0D),
                        String.format(Locale.ROOT, "%.2f", stats.castSpeed()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.programmable_staff.summary.cast_limit", stats.castLimit())
                .withStyle(ChatFormatting.WHITE)
                .append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable("tooltip.programmable_staff.summary.slots",
                        data.filledRuneCount(), slotCapacity(stack)).withStyle(ChatFormatting.AQUA)));
        if (stack.isDamaged()) {
            int remainingDurability = Math.max(0, stack.getMaxDamage() - 1 - stack.getDamageValue());
            tooltip.add(Component.translatable("tooltip.programmable_staff.summary.durability")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(remainingDurability + " / " + stack.getMaxDamage())
                            .withStyle(ChatFormatting.YELLOW)));
        }

        tooltip.add(Component.empty());
        tooltip.add(Component.translatable(stats.roleTranslationKey())
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable(stats.shuffleRunes()
                                ? "tooltip.programmable_staff.summary.cast_order.shuffled"
                                : "tooltip.programmable_staff.summary.cast_order.ordered")
                        .withStyle(ChatFormatting.LIGHT_PURPLE)));
        if (Screen.hasShiftDown()) {
            appendRuneChainTooltip(data, tooltip);
        }

        if (data.upgradeCount() > 0) {
            tooltip.add(Component.translatable("tooltip.programmable_staff.upgrades", data.upgradeCount()));
        }
    }

    private static void appendExperimentalWarnings(StaffData data, List<Component> tooltip) {
        var seen = new HashSet<SpellRuneItem>();
        for (ResourceLocation id : data.runes()) {
            if (StaffData.isEmptySlot(id) || !(BuiltInRegistries.ITEM.get(id) instanceof SpellRuneItem spell)
                    || !spell.isExperimental() || !seen.add(spell)) continue;
            if (seen.size() == 1) tooltip.add(SpellRuneItem.experimentalLabel());
            tooltip.add(Component.translatable(spell.getDescriptionId()).withStyle(ChatFormatting.GRAY)
                    .append(" · ").append(spell.riskWarning()));
        }
    }

    private static void appendRuneChainTooltip(StaffData data, List<Component> tooltip) {
        List<ResourceLocation> runeIds = new ArrayList<>();
        for (ResourceLocation runeId : data.runes()) {
            if (!StaffData.isEmptySlot(runeId)) {
                runeIds.add(runeId);
            }
        }
        if (runeIds.isEmpty()) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.programmable_staff.summary.program_title")
                .withStyle(ChatFormatting.GRAY));
        appendRuneProgramSegment(runeIds, tooltip, 0);
    }

    private static void appendRuneProgramSegment(List<ResourceLocation> runeIds,
                                                 List<Component> tooltip, int packageDepth) {
        int triggerIndex = -1;
        for (int index = 0; index < runeIds.size(); index++) {
            if (isProjectileTriggerRune(runeIds.get(index))) {
                triggerIndex = index;
                break;
            }
        }

        int visibleEnd = triggerIndex >= 0 ? triggerIndex + 1 : runeIds.size();
        ChatFormatting color = packagedRuneColor(packageDepth);
        for (int start = 0; start < visibleEnd; start += RUNES_PER_CHAIN_LINE) {
            int end = Math.min(start + RUNES_PER_CHAIN_LINE, visibleEnd);
            tooltip.add(buildRuneChainLine(runeIds.subList(start, end)).withStyle(color));
        }

        if (triggerIndex >= 0 && visibleEnd < runeIds.size()) {
            tooltip.add(Component.empty());
            appendRuneProgramSegment(runeIds.subList(visibleEnd, runeIds.size()), tooltip, packageDepth + 1);
        }
    }

    private static boolean isProjectileTriggerRune(ResourceLocation runeId) {
        String path = runeId.getPath();
        return path.endsWith("_collision") || path.endsWith("_timer") || path.endsWith("_expire");
    }

    private static ChatFormatting packagedRuneColor(int packageDepth) {
        if (packageDepth <= 0) {
            return ChatFormatting.AQUA;
        }
        return switch ((packageDepth - 1) % 3) {
            case 1 -> ChatFormatting.GOLD;
            case 2 -> ChatFormatting.GREEN;
            default -> ChatFormatting.LIGHT_PURPLE;
        };
    }

    private static MutableComponent buildRuneChainLine(List<ResourceLocation> runeIds) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < runeIds.size(); i++) {
            if (i > 0) {
                line.append(Component.literal("→").withStyle(ChatFormatting.DARK_GRAY));
            }
            line.append(Component.literal("["));
            line.append(runeName(runeIds.get(i)));
            line.append(Component.literal("]"));
        }
        return line;
    }

    private static Component runeName(ResourceLocation runeId) {
        return Component.translatable("item." + runeId.getNamespace() + "." + runeId.getPath().replace('/', '.'));
    }

    private static List<ResourceLocation> shuffledRuneProgram(List<ResourceLocation> runes, Level level) {
        List<ResourceLocation> shuffled = new ArrayList<>(runes);
        for (int i = shuffled.size() - 1; i > 0; i--) {
            int swapIndex = level.getRandom().nextInt(i + 1);
            ResourceLocation current = shuffled.get(i);
            shuffled.set(i, shuffled.get(swapIndex));
            shuffled.set(swapIndex, current);
        }
        return List.copyOf(shuffled);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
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
