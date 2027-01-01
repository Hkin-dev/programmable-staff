import re


def transform(k, t, v, minor):
    if v == "1.21.11":
        t = t.replace("ResourceLocation", "Identifier").replace(
            ".location()", ".identifier()"
        )
    t = re.sub(r",\s*bus\s*=\s*EventBusSubscriber.Bus.MOD", "", t)
    for a, b in [
        (".getMinBuildHeight()", ".getMinY()"),
        (".getMaxBuildHeight()", ".getMaxY()"),
        (".getAllKeys()", ".keySet()"),
        ("InteractionResultHolder<ItemStack>", "InteractionResult"),
        ("InteractionResultHolder", "InteractionResult"),
        ("InteractionResult.fail(stack)", "InteractionResult.FAIL"),
        ("InteractionResult.consume(stack)", "InteractionResult.CONSUME"),
        (
            "InteractionResult.sidedSuccess(stack, level.isClientSide())",
            "InteractionResult.SUCCESS",
        ),
        ("UseAnim", "ItemUseAnimation"),
        ("getItemUseAnimationation", "getUseAnimation"),
        ("world.item.ItemUseAnimation", "world.item.ItemUseAnimation"),
        ("MobEffects.MOVEMENT_SLOWDOWN", "MobEffects.SLOWNESS"),
        ("MobEffects.HEAL", "MobEffects.INSTANT_HEALTH"),
        ("MobEffects.HARM", "MobEffects.INSTANT_DAMAGE"),
        ("RelativeMovement", "Relative"),
        ("MobSpawnType", "EntitySpawnReason"),
        (".registryOrThrow(", ".lookupOrThrow("),
        (".getInventory().selected", ".getInventory().getSelectedSlot()"),
        ("BuiltInRegistries.ITEM.get(", "BuiltInRegistries.ITEM.getValue("),
        (".getHolder(", ".get("),
        (".getNormal()", ".getUnitVec3i()"),
        ("NbtUtils.createUUID(", "net.minecraft.core.UUIDUtil.uuidToIntArrayTag("),
        (".getCompound(", ".getCompoundOrEmpty("),
        (".getList(", ".getListOrEmpty("),
    ]:
        if minor < 5 and a in (
            ".getAllKeys()",
            "MobEffects.MOVEMENT_SLOWDOWN",
            "MobEffects.HEAL",
            "MobEffects.HARM",
            ".getCompound(",
            ".getList(",
            "NbtUtils.createUUID(",
        ):
            continue
        t = t.replace(a, b)
    if minor >= 5:
        t = re.sub(
            r"\.getListOrEmpty\(([^,\n]+),\s*(?:Tag\.TAG_\w+|\d+)\)",
            r".getListOrEmpty(\1)",
            t,
        )
        t = re.sub(r"\.contains\(([^,\n]+),\s*Tag\.TAG_\w+\)", r".contains(\1)", t)
        t = re.sub(
            r"\.get(Int|Boolean|Long|String|Double|Float|Byte|Short)\(([^()\n,]+)\)",
            lambda m: ".get"
            + m[1]
            + "Or("
            + m[2]
            + ", "
            + {
                "Boolean": "false",
                "String": '""',
                "Byte": "(byte)0",
                "Short": "(short)0",
            }.get(m[1], "0")
            + ")",
            t,
        )
        t = re.sub(
            r"\.getUUID\(([^()\n]+)\)",
            r".read(\1,net.minecraft.core.UUIDUtil.CODEC).orElseThrow()",
            t,
        )
        t = re.sub(
            r"\.hasUUID\(([^()\n]+)\)",
            r".read(\1,net.minecraft.core.UUIDUtil.CODEC).isPresent()",
            t,
        )
        t = re.sub(
            r"\.putUUID\(([^,]+),", r".store(\1,net.minecraft.core.UUIDUtil.CODEC,", t
        )
        t = re.sub(
            r"\bNbtUtils.loadUUID\((\w+)\)",
            r"net.minecraft.core.UUIDUtil.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,\1).getOrThrow()",
            t,
        )
    t = re.sub(r"\b(\w+)\.server\b(?![.(])", r"\1.getServer()", t)
    if k == "StaffItem":
        i = t.index("public void releaseUsing")
        j = t.index("private void cast", i)
        t = (
            t[:i]
            + t[i:j]
            .replace("void releaseUsing", "boolean releaseUsing")
            .replace("return;", "return false;")
            .replace(
                "cast(level, player, stack, data);",
                "cast(level, player, stack, data); return true;",
            )
            + t[j:]
        )
    t = t.replace("player.server.", "player.getServer().").replace(
        "p.server.", "p.getServer()."
    )
    t = re.sub(
        r"\.getGameRules\(\).getBooleanOr\(([^,]+), false\)",
        r".getGameRules().getBoolean(\1)",
        t,
    )
    t = t.replace(
        "player.level().getGameRules()",
        "((net.minecraft.server.level.ServerLevel)player.level()).getGameRules()",
    )
    t = t.replace(".getHolderOrThrow(", ".getOrThrow(").replace(
        "AnvilRepairEvent", "AnvilCraftEvent.Post"
    )
    t = t.replace(
        "net.minecraft.core.UUIDUtil.uuidToIntArrayTag(",
        "com.hkin.programmable_staff.ProgrammableStaff.uuid(",
    )
    if minor >= 5:
        if k == "ProgrammableStaff":
            t = t.replace(
                "public ProgrammableStaff(IEventBus",
                """private static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.server.level.TicketType> TICKETS =
                net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.TICKET_TYPE,MODID);
        public static final java.util.function.Supplier<net.minecraft.server.level.TicketType> WORLD_HEART = TICKETS.register("world_heart",ProgrammableStaff::ticket);
        public static final java.util.function.Supplier<net.minecraft.server.level.TicketType> VIRTUAL_FLIGHT = TICKETS.register("virtual_flight",ProgrammableStaff::ticket);
        private static net.minecraft.server.level.TicketType ticket(){return new net.minecraft.server.level.TicketType(0L,false,TicketType.TicketUse.LOADING_AND_SIMULATION);}
        public ProgrammableStaff(IEventBus""",
            ).replace(
                "import net.neoforged.fml.ModContainer;",
                "import net.neoforged.fml.ModContainer;\nimport net.minecraft.server.level.TicketType;",
            )
            t = t.replace(
                "modEventBus.addListener(PreviousRelease::onModMismatch);",
                "TICKETS.register(modEventBus);\n        modEventBus.addListener(PreviousRelease::onModMismatch);",
            )
            t = t.replace(
                "public static final String MODID",
                "public static net.minecraft.nbt.Tag uuid(java.util.UUID value){return net.minecraft.core.UUIDUtil.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,value).getOrThrow();}\n    public static final String MODID",
            )
    t = re.sub(
        r"(\w+)\.getHandSlots\(\)",
        r"java.util.List.of(\1.getMainHandItem(),\1.getOffhandItem())",
        t,
    )
    if minor >= 5:
        t = re.sub(
            r'\.getLongArray\((\w+|"[^"]+")\)',
            r".getLongArray(\1).orElseGet(()->new long[0])",
            t,
        )
    t = t.replace(
        ".create(level);",
        ".create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGER);",
    ).replace(".moveTo(", ".snapTo(")
    t = t.replace("target.hurt(source,", "target.hurtOrSimulate(source,").replace(
        "victim.isInvulnerableTo(source)",
        "victim.isInvulnerableTo((ServerLevel)victim.level(),source)",
    )
    t = t.replace("InteractionResult.pass(held)", "InteractionResult.PASS").replace(
        "InteractionResult.fail(held)", "InteractionResult.FAIL"
    )
    t = re.sub(
        r"InteractionResult.sidedSuccess\(.*?\bisClientSide\(\)\)",
        "InteractionResult.SUCCESS",
        t,
    )
    t = t.replace(".addCooldown(this, 15)", ".addCooldown(held, 15)").replace(
        "result.indicateItemUse()", "result instanceof InteractionResult.Success"
    )
    t = t.replace("key.getAsString()", 'key.asString().orElse("")').replace(
        "structure == type)", "structure == type.value())"
    )
    t = t.replace(
        "new DustParticleOptions(new Vector3f(.89f, .015f, .055f),",
        "new DustParticleOptions(0xe3040e,",
    ).replace(
        "new DustParticleOptions(Vec3.fromRGB24(rgb).toVector3f(),",
        "new DustParticleOptions(rgb,",
    )
    t = t.replace(
        "server.sendParticles(player, type, true,",
        "server.sendParticles(player, type, true, false,",
    )
    t = t.replace(
        "applyInstantenousEffect(null,null,living",
        "applyInstantenousEffect((ServerLevel)living.level(),null,null,living",
    )
    if minor >= 5:
        t = t.replace(", net.minecraft.nbt.Tag.TAG_COMPOUND)", ")").replace(
            "event.setCost(1)", "event.setXpCost(1)"
        )
    t = t.replace(".isSolidRender(level, floor.below())", ".isSolidRender()").replace(
        ".isSolidRender(level,pos)", ".isSolidRender()"
    )
    t = t.replace(
        "Clearable.tryClear(level.getBlockEntity(pos));",
        "{ if (level.getBlockEntity(pos) instanceof Clearable c) c.clearContent(); }",
    ).replace(
        "Clearable.tryClear(e);", "{ if (e instanceof Clearable c) c.clearContent(); }"
    )
    t = t.replace(
        "player.getYRot(), player.getXRot(), java.util.Set.of(Relative.X_ROT, Relative.Y_ROT)",
        "player.getYRot(), player.getXRot()",
    )
    if minor >= 5:
        t = re.sub(
            r"(\w+)\.save\(player.registryAccess\(\)\)",
            r"ItemStack.CODEC.encodeStart(player.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),\1).getOrThrow()",
            t,
        )
        t = t.replace(
            "ItemStack.parse(player.registryAccess(), tag)",
            "ItemStack.CODEC.parse(player.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), tag)",
        )
        t = t.replace(
            "ItemStack.parseOptional(player.registryAccess(),data(staff).copyTag().getCompoundOrEmpty(STONE))",
            "ItemStack.CODEC.parse(player.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),data(staff).copyTag().getCompoundOrEmpty(STONE)).result().orElse(ItemStack.EMPTY)",
        )
    t = t.replace("import net.minecraft.world.item.EnchantedBookItem;", "").replace(
        "EnchantedBookItem.createForEnchantment",
        "net.minecraft.world.item.enchantment.EnchantmentHelper.createBook",
    )
    if minor >= 5:
        if k == "StaffEnchantmentSelectionMixin":
            t = t.replace("candidate.enchantment.", "candidate.enchantment().").replace(
                "picked.enchantment)", "picked.enchantment())"
            )
    if k == "ModEntities":
        t = re.sub(
            r"\.build\(([^)]+)\)",
            r".build(net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,\1)))",
            t,
        )
    if k in ("AbstractSpellProjectile", "ElementalProjectile", "MagicBoltProjectile"):
        t = t.replace(
            "super(type, owner, level);",
            "super(type, level); setOwner(owner); setPos(owner.getX(),owner.getEyeY()-.1,owner.getZ());",
        )
        if minor >= 6:
            for verb, typ in [("add", "ValueOutput"), ("read", "ValueInput")]:
                t = t.replace(
                    verb + "AdditionalSaveData(CompoundTag data)",
                    verb
                    + "AdditionalSaveData(net.minecraft.world.level.storage."
                    + typ
                    + " data)",
                )
            if k == "AbstractSpellProjectile":
                t = t.replace(
                    'data.put("SpellContacts", contacts);',
                    'data.store("SpellContacts", net.minecraft.core.UUIDUtil.CODEC.listOf(), java.util.List.copyOf(crossing));',
                )
                i = t.index("        String age =")
                j = t.index("\n    }", i)
                t = (
                    t[:i]
                    + """        tickCount = Math.max(0,data.getIntOr("SpellAge",0));
        crossing = data.read("SpellContacts",net.minecraft.core.UUIDUtil.CODEC.listOf()).map(HashSet::new).orElse(null);"""
                    + t[j:]
                )
    if k == "StaffHolderSet":
        t = t.replace(
            "private static final class Type",
            "public boolean isBound(){return true;}\n    private static final class Type",
        )
    if k == "StaffUpgradeRecipe":
        i = t.index("    @Override\n    public boolean isTemplate")
        j = t.index("    public static class Serializer", i)
        t = (
            t[:i]
            + """    public Optional<Ingredient> templateIngredient(){return Optional.of(template);}
    public Ingredient baseIngredient(){return base;}
    public Optional<Ingredient> additionIngredient(){return Optional.of(addition);}
    public RecipeSerializer<? extends SmithingRecipe> getSerializer(){return ModRecipes.STAFF_UPGRADE_SERIALIZER.get();}
    public net.minecraft.world.item.crafting.PlacementInfo placementInfo(){return net.minecraft.world.item.crafting.PlacementInfo.create(java.util.List.of(template,base,addition));}
"""
            + t[j:]
        )
    if minor >= 5:
        if k in ("SunLedger", "ScarletWastes"):
            name = "SunLedger.KEY" if k == "SunLedger" else "FILE"
            t = re.sub(
                r"private static final (?:SavedData\.)?Factory<.*?;",
                f"private static final net.minecraft.world.level.saveddata.SavedDataType<{k}> FACTORY = new net.minecraft.world.level.saveddata.SavedDataType<>({name},{k}::new,CompoundTag.CODEC.xmap(tag -> load(tag,null), data -> data.save(new CompoundTag(),null)));",
                t,
            )
            t = re.sub(r"FACTORY, (KEY|FILE)\)", "FACTORY)", t).replace(
                "@Override\n    public CompoundTag save", "public CompoundTag save"
            )
        if k in ("WorldHeart", "VirtualFlight"):
            key = "world_heart" if k == "WorldHeart" else "virtual_flight"
            t = re.sub(
                r"TicketType<ChunkPos> TICKET = TicketType.create\([^;]+;",
                "java.util.function.Supplier<TicketType> TICKET = com.hkin.programmable_staff.ProgrammableStaff."
                + key.upper()
                + ";",
                t,
            )
            t = re.sub(
                r"(add|remove)RegionTicket\(TICKET, pos, (\w+), pos\)",
                r"\1TicketWithRadius(TICKET.get(), pos, \2)",
                t,
            )
    if k == "FlowerRot":
        t = t.replace("import net.neoforged.neoforge.common.EffectCure;", "").replace(
            "victim.spawnAtLocation(Items.ROSE_BUSH)",
            "victim.spawnAtLocation(level,Items.ROSE_BUSH)",
        )
        t = re.sub(r"@Override\s*public void fillEffectCures[^}]+}", "", t)
        t = t.replace(
            "applyEffectTick(LivingEntity",
            "applyEffectTick(ServerLevel world, LivingEntity",
        )
    if k == "StaffItem":
        t = t.replace(
            "@Override\n    public boolean isValidRepairItem",
            "public boolean isValidRepairItem",
        ).replace("super.isValidRepairItem(stack, repair)", "false")
        if minor >= 5:
            t = t.replace(
                "inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected)",
                "inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot)",
            ).replace("entity, slotId, isSelected", "entity, slot")
            t = (
                t.replace("boolean hurtEnemy(", "void hurtEnemy(")
                .replace(
                    "return super.hurtEnemy(stack, target, attacker);",
                    "super.hurtEnemy(stack, target, attacker); return;",
                )
                .replace(
                    "EquipmentSlot.MAINHAND);\n        return true;",
                    "EquipmentSlot.MAINHAND);",
                )
            )
        t = t.replace(
            ".getDescription()", ".getDefaultInstance().getHoverName()"
        ).replace(
            "@Override\n    public boolean isEnchantable",
            "public boolean isEnchantable",
        )
    if k == "StaffCatalog":
        t = t.replace(
            "return new StaffItem(new Item.Properties().stacksTo(1).durability(stats.durability()).rarity(rarity),",
            "var props=new Item.Properties().stacksTo(1).durability(stats.durability()).rarity(rarity).enchantable(15); if (traits.repairMaterial()!=null) props.repairable(traits.repairMaterial()); return new StaffItem(props,",
        )
    if minor >= 5:
        t = re.sub(
            r"public void appendHoverText\(ItemStack stack, TooltipContext (\w+), List<Component> (\w+), TooltipFlag (\w+)\) {",
            r"public void appendHoverText(ItemStack stack, TooltipContext \1, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> sink, TooltipFlag \3) { List<Component> \2=new java.util.ArrayList<>(); buildLines(stack,\1,\2,\3); \2.forEach(sink); }\n    private void buildLines(ItemStack stack, TooltipContext \1, List<Component> \2, TooltipFlag \3) {",
            t,
        )
    if k == "ModItems":
        t = t.replace(
            "var item = ITEMS.register(id, factory);",
            "var item = ITEMS.<Item>register(id, key -> { current=key; try {return factory.get();} finally {current=null;} });",
        ).replace(
            "public class ModItems {",
            """public class ModItems {
    private static ResourceLocation current;
    public static Item.Properties props(){return new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,current));}""",
        )
    t = re.sub(
        r"new (?:Item\.)?Properties\(\)(?!\.setId)",
        "com.hkin.programmable_staff.item.ModItems.props()",
        t,
    )
    if v == "1.21.11":
        t = t.replace("ResourceLocation", "Identifier")
    t = t.replace("EntitySpawnReason.TRIGGER)", "EntitySpawnReason.TRIGGERED)").replace(
        "@Override\n    public int getEnchantmentValue",
        "public int getEnchantmentValue",
    )
    if minor >= 5:
        t = t.replace(
            "arrow.setBaseDamage(state.harmless",
            'arrow.getPersistentData().putDouble("programmable_staff:base_damage", state.harmless ? 0 : def.damage+state.damageBoost); arrow.setBaseDamage(state.harmless',
        ).replace(
            "arrow.getBaseDamage()",
            'arrow.getPersistentData().getDoubleOr("programmable_staff:base_damage",2.0)',
        )
    t = t.replace(
        "NbtOps.INSTANCE), tag).orElseThrow()", "NbtOps.INSTANCE), tag).getOrThrow()"
    )
    if minor >= 6:
        t = t.replace(
            "addAdditionalSaveData(CompoundTag tag)",
            "addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput tag)",
        ).replace(
            "readAdditionalSaveData(CompoundTag tag)",
            "readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput tag)",
        )
    if v != "1.21.8":
        t = re.sub(r"\b(p|player|victim)\.getServer\(\)", r"\1.level().getServer()", t)
    if v == "1.21.11":
        for group, names in [
            ("arrow", "AbstractArrow Arrow"),
            (
                "hurtingprojectile",
                "LargeFireball SmallFireball Fireball AbstractHurtingProjectile",
            ),
            ("throwableitemprojectile", "ThrowableItemProjectile ThrownEnderpearl"),
        ]:
            for name in names.split():
                t = t.replace(
                    ".projectile." + name, ".projectile." + group + "." + name
                )
        t = t.replace(
            "world.level.GameRules", "world.level.gamerules.GameRules"
        ).replace(".hasImpulse", ".needsSync")
        t = t.replace(
            ".getServer().isPvpAllowed()",
            ".getGameRules().get(net.minecraft.world.level.gamerules.GameRules.PVP)",
        )
        t = t.replace(".getGameRules().getBoolean(", ".getGameRules().get(")
        t = (
            t.replace("RULE_MOBGRIEFING", "MOB_GRIEFING")
            .replace("RULE_DOMOBLOOT", "MOB_DROPS")
            .replace("RULE_KEEPINVENTORY", "KEEP_INVENTORY")
            .replace("RULE_DOFIRETICK)", "FIRE_SPREAD_RADIUS_AROUND_PLAYER)!=0")
        )
        t = t.replace(
            "net.minecraft.client.renderer.RenderType;",
            "net.minecraft.client.renderer.rendertype.RenderType;",
        )
    if v != "1.21.8":
        t = t.replace(
            "0L,false,TicketType.TicketUse.LOADING_AND_SIMULATION",
            "0L,TicketType.FLAG_LOADING|TicketType.FLAG_SIMULATION",
        )
        t = re.sub(r"\.isClientSide\b(?!\()", ".isClientSide()", t)
        t = t.replace(
            "player, harvest, level.getFluidState(pos)",
            "player, player.getMainHandItem(), harvest, level.getFluidState(pos)",
        )
        t = t.replace(
            "net.minecraft.core.particles.SimpleParticleType type, int count",
            "net.minecraft.core.particles.ParticleOptions type, int count",
        )
        t = t.replace(
            "ParticleTypes.FLASH,",
            "net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH,0xffffffff),",
        )
        t = t.replace(
            "FMLEnvironment.dist.isClient()", "FMLEnvironment.getDist().isClient()"
        ).replace(
            "Screen.hasShiftDown()",
            "net.minecraft.client.Minecraft.getInstance().hasShiftDown()",
        )
    if v == "1.21.11":
        t = t.replace(
            "boss.EnderDragonPart", "boss.enderdragon.EnderDragonPart"
        ).replace(
            "instanceof Fireball",
            "instanceof net.minecraft.world.entity.projectile.hurtingprojectile.Fireball",
        )
        t = t.replace(
            "player.playNotifySound(",
            "player.level().playSound(null,player.blockPosition(),",
        )
        t = t.replace(
            "l.getMoonPhase()==0", "Math.floorMod(l.getDayTime()/24000,8)==0"
        ).replace("level.getSunAngle(0)", "(level.getDayTime()/24000.0-.25)*Math.PI*2")
        t = t.replace(
            "victim.level().getGameRules()",
            "((net.minecraft.server.level.ServerLevel)victim.level()).getGameRules()",
        )
        t = t.replace(
            "canInteractWithBlock(", "isWithinBlockInteractionRange("
        ).replace(
            "!level.dimensionType().ultraWarm()",
            "level.dimension()!=net.minecraft.world.level.Level.NETHER",
        )
    from visuals import supported, visual

    if k in supported:
        return visual(k, t, v)
    if k in ("StaffEditScreen", "WandPanel"):
        t = re.sub(r"(?<!withColor\()0x([0-9a-fA-F]{6})\b", r"0xff\1", t)
        t = t.replace(
            "PacketDistributor.sendToServer(",
            "net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(",
        )
        if minor >= 6:
            t = t.replace(".pose().pushPose()", ".pose().pushMatrix()").replace(
                ".pose().popPose()", ".pose().popMatrix()"
            )
            t = re.sub(
                r"(\.pose\(\)\.(?:translate|scale)\(.*), (?:400|0|1)\);", r"\1);", t
            )
            t = t.replace("g.flush();", "").replace(
                ".renderTooltip(font,", ".setTooltipForNextFrame(font,"
            )
        t = t.replace(
            ".blitSprite(",
            ".blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ",
        )

        def blit(m):
            args = m[1].split(", ")
            if len(args) == 6:
                args += ["256", "256"]
            else:
                args = args[:2] + args[4:6] + args[2:4] + args[6:]
            return (
                "graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, CONTAINER, "
                + ", ".join(args)
                + ");"
            )

        t = re.sub(r"graphics.blit\(CONTAINER, (.*)\);", blit, t)
        if v != "1.21.8":
            t = re.sub(
                r"\b(has(?:Alt|Control|Shift)Down)\(\)",
                r"net.minecraft.client.Minecraft.getInstance().\1()",
                t,
            )
            for name, extra in [
                ("mouseClicked", ", boolean twice"),
                ("mouseReleased", ""),
            ]:
                t = t.replace(
                    name + "(double x, double y, int button) {",
                    name
                    + "(net.minecraft.client.input.MouseButtonEvent click"
                    + extra
                    + ") { double x=click.x(), y=click.y(); int button=click.button();",
                )
                t = t.replace(
                    name + "(x, y, button)",
                    name + "(click" + (", twice" if extra else "") + ")",
                )
            t = t.replace(
                "charTyped(char c, int mods)",
                "charTyped(net.minecraft.client.input.CharacterEvent typed)",
            ).replace("charTyped(c, mods)", "charTyped(typed)")
            t = t.replace(
                "keyPressed(int key, int scan, int mods) {",
                "keyPressed(net.minecraft.client.input.KeyEvent keyEvent) { int key=keyEvent.key(), scan=keyEvent.scancode(), mods=keyEvent.modifiers();",
            ).replace("keyPressed(key, scan, mods)", "keyPressed(keyEvent)")
    if k == "BlenderStaffItemRenderer":
        t = t.replace(
            "import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;",
            "import net.minecraft.client.renderer.special.SpecialModelRenderer;",
        )
        t = t.replace(
            "extends BlockEntityWithoutLevelRenderer",
            "implements SpecialModelRenderer<ItemStack>",
        )
        t = (
            t[: t.index("    public BlenderStaffItemRenderer()")]
            + """    public record Model() implements SpecialModelRenderer.Unbaked {
        public static final com.mojang.serialization.MapCodec<Model> CODEC=com.mojang.serialization.MapCodec.unit(new Model());
        public com.mojang.serialization.MapCodec<Model> type(){return CODEC;}
        public BlenderStaffItemRenderer bake("""
            + (
                "EntityModelSet"
                if v == "1.21.8"
                else "SpecialModelRenderer.BakingContext"
            )
            + """ context){return new BlenderStaffItemRenderer();}
    }
    public ItemStack extractArgument(ItemStack stack){return stack;}
    public void getExtents("""
            + (
                "java.util.function.Consumer<org.joml.Vector3fc> out"
                if v == "1.21.11"
                else "java.util.Set<Vector3f> out"
            )
            + """){
        for(int i=0;i<8;i++) out."""
            + ("accept" if v == "1.21.11" else "add")
            + """(new Vector3f(i&1,(i>>1)&1,(i>>2)&1));
    }
    public void """
            + ("render" if v == "1.21.8" else "submit")
            + """(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                             """
            + (
                "MultiBufferSource buffers, int light, int overlay, boolean foil)"
                if v == "1.21.8"
                else "net.minecraft.client.renderer.SubmitNodeCollector nodes, int light, int overlay, boolean foil, int outline)"
            )
            + """ {
"""
            + t[t.index("        boolean gui =") :]
        )
        t = t.replace("mc.getTimer()", "mc.getDeltaTracker()").replace(
            "var holder = held ? StaffHeldContext.holder() : null;",
            "var holder = firstPerson ? mc.player : StaffHeldContext.holder();",
        )
        t = t.replace("boolean foil = stack.hasFoil();", "")
        t = t.replace("getFoilBufferDirect", "getFoilBuffer")
        t = t.replace(
            "net.minecraft.client.ParticleStatus",
            "net.minecraft.server.level.ParticleStatus",
        )
        if v != "1.21.8":
            t = t.replace(
                "focus(poses.last(), buffers, core.group(), core.color(), sweep.draw() * chant, seconds);",
                """float power=sweep.draw()*chant;
            nodes.submitCustomGeometry(poses,RenderType.debugQuads(),(pose,vertices)->focus(pose,vertices,core.group(),core.color(),power,seconds));""",
            )
            t = t.replace(
                "focus(PoseStack.Pose pose, MultiBufferSource buffers",
                "focus(PoseStack.Pose pose, VertexConsumer out",
            ).replace("var out = buffers.getBuffer(RenderType.debugQuads());", "")
            if v == "1.21.11":
                t = t.replace(
                    "RenderType.debugQuads()",
                    "net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads()",
                )
        if v != "1.21.8":
            t = (
                t[: t.index("            // Reuse consecutive")]
                + """            RenderType layer=batch.renderType();
            int glowLight=coreLight;
            nodes.submitCustomGeometry(poses,layer,(pose,out)->{
"""
                + t[t.index("            float[] vertices =") :]
            )
            t = t.replace("consumer.addVertex(", "out.addVertex(").replace(
                "            if (animated) poses.popPose();",
                "            });\n            if (animated) poses.popPose();",
            )
            t = (
                t.replace("        Vector3f position = new Vector3f();", "")
                .replace("        Vector3f normal = new Vector3f();", "")
                .replace("int glowLight=coreLight;", "")
                .replace(
                    "            float[] vertices = batch.vertices();",
                    "            var position=new Vector3f(); var normal=new Vector3f(); float[] vertices = batch.vertices();",
                )
            )
        if v == "1.21.11":
            t = t.replace(
                "RenderType.entityCutoutNoCull(",
                "net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(",
            )
    if k == "ProgrammableStaffClientEvents":
        t = re.sub(
            r"import .*(?:\.model\.|\.particle\.|RegisterClientReloadListenersEvent).*;\n",
            "",
            t,
        )
        t = (
            t[
                : t.index(
                    "    @SubscribeEvent\n    public static void registerParticleProviders"
                )
            ]
            + """    @SubscribeEvent
    public static void special(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event){
        event.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"staff"),BlenderStaffItemRenderer.Model.CODEC);
    }
"""
            + t[
                t.index(
                    "    @SubscribeEvent\n    public static void registerEntityRenderers"
                ) : t.index(
                    "    @SubscribeEvent\n    public static void registerClientExtensions"
                )
            ]
            + "}\n"
        )

        if v == "1.21.11":
            t = t.replace("ResourceLocation", "Identifier")
    if k in ("ProjectileMotion", "ProjectilePixels"):
        return t
    if k in (
        "MagicBoltProjectileRenderer",
        "ElementalProjectileRenderer",
        "SawBladeProjectileRenderer",
    ):
        name = k.removesuffix("Renderer")
        elm = k.startswith("Elemental")
        entity = "shot" if elm else "entity"
        poses = "stack" if elm else "poseStack"
        t = t.replace("extends EntityRenderer<", "extends ShotRenderer<")
        t = re.sub(
            r"    @Override\n    public Vec3 getRenderOffset.*?\n    }\n",
            "",
            t,
            flags=re.S,
        )
        t = re.sub(
            r"    public void render\(.*?\{",
            "    public void draw(Frame "
            + entity
            + ",PoseStack "
            + poses
            + ", VertexConsumer vertices,org.joml.Quaternionf camera,boolean trail){\n        float "
            + ("partial" if elm else "partialTick")
            + "="
            + entity
            + ".partial;",
            t,
            flags=re.S,
        )
        t = t.replace(name + " " + entity, "Frame " + entity)
        t = re.sub(
            r"        if \(shot.isIce\(\) && ProjectileBatch.*?\n        }\n",
            "",
            t,
            flags=re.S,
        )
        t = re.sub(r"        super.render\(.*?;\n", "", t)
        t = re.sub(
            r"ProjectileMotion.align\((\w+), (\w+), .+?\);",
            r"\1.mulPose(\2.facing);",
            t,
        )
        t = t.replace("entityRenderDispatcher.cameraOrientation()", "camera")
        t = re.sub(
            r"buffers.getBuffer\(RenderType.entityCutoutNoCull\((?:\w+|getTextureLocation\(shot\))\)\)",
            "vertices",
            t,
        )
        t = t.replace(
            "renderBolt(entity, age, poseStack, buffers);",
            "renderBolt(entity, age, poseStack, vertices, camera);",
        ).replace(
            "MultiBufferSource buffers) {",
            "VertexConsumer vertices, org.joml.Quaternionf camera) {",
        )
        if elm:
            t = t.replace(
                "mini(stack, buffers, out, shot, age, seed);",
                "mini(stack, vertices, shot, age, seed, camera, trail);",
            )
            t = t.replace(
                "private void mini(PoseStack stack, MultiBufferSource buffers, VertexConsumer core,",
                "@Override ResourceLocation trail(Frame f){return !f.ice && !f.blackHole ? WHITE : null;}\n    private void mini(PoseStack stack, VertexConsumer vertices,",
            )
            t = t.replace(
                "float age, float seed) {",
                "float age, float seed, org.joml.Quaternionf camera,boolean trail) {",
            )
            t = t.replace(
                "ProjectilePixels.sprite(core,",
                "if(!trail){ProjectilePixels.sprite(vertices,",
            ).replace(
                "0xFFFFFFFF);\n\n        Vector3f travel",
                "0xFFFFFFFF);return;}\n\n        Vector3f travel",
            )
        t = t.replace(
            'ResourceLocation.withDefaultNamespace("textures/misc/white.png")',
            'ProjectilePixels.texture("solid")',
        ).replace(
            'Identifier.withDefaultNamespace("textures/misc/white.png")',
            'ProjectilePixels.texture("solid")',
        )
        return t.replace("ResourceLocation", "Identifier") if v == "1.21.11" else t
    if "package com.hkin.programmable_staff.client.renderer;" in t and k not in (
        "CoreGlow",
        "BlenderStaffItemRenderer",
        "StaffHeldContext",
        "StaffMotionState",
        "StaffMotionCurve",
    ):
        return None
    if (
        "package com.hkin.programmable_staff.client.model;" in t
        or "package com.hkin.programmable_staff.client.particle;" in t
    ):
        return None
    if k in ("StaffHumanoidPoseMixin", "StaffHeldItemMixin", "StaffHeldLayerMixin"):
        return None
    if k == "ProgrammableStaffClientEvents":
        extra = ", random" if v != "1.21.8" else ""
        t = (
            t[:-2]
            + """    @SubscribeEvent public static void particles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event){
        for(var type:java.util.List.of(ModParticles.IMPLOSION.get(),ModParticles.CAST_CIRCLE.get(),ModParticles.ARCANE_BEAM.get(),ModParticles.SABER_BEAM.get()))
            event.registerSpecial(type,(particle,level,x,y,z,dx,dy,dz"""
            + extra
            + """)->{
                SpellEffects.emit(particle,level,x,y,z,dx,dy,dz);
                return null;
            });
    }
}
"""
        )
    if k == "SunSightCameraMixin" and v == "1.21.11":
        t = t.replace("this).getEntity()", "this).entity()")
    if k == "TimeParticleMixin" and v != "1.21.8":
        t = t.replace("@Shadow protected float roll, oRoll;", "").replace(
            "oRoll = roll;", ""
        )
    if k == "TimeParticleEngineMixin" and v != "1.21.8":
        t = (
            t.replace("ParticleEngine", "ParticleGroup")
            .replace("TimeParticleGroupMixin", "TimeParticleEngineMixin")
            .replace(
                '{"add(Lnet/minecraft/client/particle/Particle;)V", "tickParticle"}',
                '"add"',
            )
        )
    if k == "ProgrammableStaffClientEvents":
        t = t.replace(
            "import com.hkin.programmable_staff.ProgrammableStaff;",
            "import com.hkin.programmable_staff.ProgrammableStaff;\nimport com.hkin.programmable_staff.particle.ModParticles;",
        )
    if v == "1.21.10":
        t = t.replace(".renderOutline(", ".submitOutline(")
    if k == "BrushOpusMixin":
        t = t.replace("Player player, CallbackInfo ci", "CallbackInfo ci")
    if k == "TimeFluidMixin":
        t = t.replace(
            "$pauseFluid(Level level,",
            "$pauseFluid(net.minecraft.server.level.ServerLevel level,",
        )
    if k == "TimeDamageMixin":
        t = t.replace('method = "hurt"', 'method = "hurtServer"').replace(
            "$delayStrike(DamageSource source,",
            "$delayStrike(net.minecraft.server.level.ServerLevel world, DamageSource source,",
        )
    if k == "SpellSelfHitMixin":
        t = t.replace('method = "hurt"', 'method = "hurtServer"')
    if k == "SpellArrowMixin":
        t = t.replace('method = "tick"', 'method = "canHitEntity"')
    if k == "StaffAnvilMixin":
        t = t.replace('method = "createResult"', 'method = "createResultInternal"')
    if k == "SpellOwnerMixin":
        t = t[: t.index('    @WrapOperation(method = "checkLeftOwner"')] + "}\n"
    if k == "EntityLoadMixin" and minor >= 6:
        t = t.replace(
            "CompoundTag entity, CallbackInfo",
            "net.minecraft.world.level.storage.ValueInput entity, CallbackInfo",
        ).replace(
            "PreviousRelease.readEntity(entity);",
            "if(entity instanceof EntityInputAccess old) PreviousRelease.readEntity(old.programmable_staff$entityTag());",
        )
    if k == "TimeParticleEngineMixin" and v != "1.21.8":
        t = t.replace('method = "add"', 'method = {"add", "tickParticle"}')
    if k == "ModItems":
        t = (
            t.replace(
                "private static ResourceLocation current;",
                "private static final ThreadLocal<ResourceLocation> current=new ThreadLocal<>();",
            )
            .replace(
                "private static Identifier current;",
                "private static final ThreadLocal<Identifier> current=new ThreadLocal<>();",
            )
            .replace("ITEM,current)", "ITEM,current.get())")
            .replace("current=key;", "current.set(key);")
            .replace("current=null;", "current.remove();")
        )
    if k == "StaffCasting":
        t = t.replace(
            "if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer\n",
            "if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer) && serverPlayer.connection!=null\n",
        )
    return t
