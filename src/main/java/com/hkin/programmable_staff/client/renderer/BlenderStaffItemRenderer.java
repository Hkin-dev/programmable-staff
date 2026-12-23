package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.StaffItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shared mesh renderer for held items, dropped items and display entities. */
public final class BlenderStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final Map<String, StaffMesh> meshes = new HashMap<>();

    public BlenderStaffItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        // Parse during resource loading, never on the first frame of equipping a staff.
        meshes.clear();
        for (var path : resourceManager.listResources("staff_meshes", key ->
                key.getNamespace().equals(ProgrammableStaff.MODID) && key.getPath().endsWith(".json")).keySet()) {
            String file = path.getPath();
            String id = file.substring("staff_meshes/".length(), file.length() - ".json".length());
            if (BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, id))
                    instanceof StaffItem) {
                meshes.put(id, load(resourceManager, id));
            }
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                             MultiBufferSource buffers, int light, int overlay) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (context == ItemDisplayContext.GUI) {
            renderThumbnail(stack, id, poses, buffers, light);
            return;
        }
        StaffMesh mesh = meshes.computeIfAbsent(id, key -> load(Minecraft.getInstance().getResourceManager(), key));
        var mc = Minecraft.getInstance();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        double seconds = mc.level == null ? 0 : (mc.level.getGameTime() + (double) partial) / 20.0;
        boolean firstPerson = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean held = firstPerson || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var holder = StaffHeldContext.holder();
        var motion = StaffMotionCurve.IDLE;
        double chargeTime = 0;
        float sign = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? -1 : 1;
        if (held && holder != null) {
            InteractionHand hand = resolveHand(holder, stack, sign < 0, firstPerson);
            motion = StaffMotionState.sample(holder, hand, partial);
            if (holder.isUsingItem() && holder.getUsedItemHand() == hand && holder.getUseItem().is(stack.getItem())) {
                chargeTime = Math.max(0, holder.getTicksUsingItem() - 1 + partial) / 20.0;
            }
        }
        poses.pushPose();
        if (held) {
            // ItemRenderer first subtracts half a block. Place the actual leather-grip center at that origin.
            poses.translate(.5F, .5F, .5F);
            float wrist = sign * mesh.roll() * motion.roll();
            poses.mulPose(Axis.ZP.rotationDegrees(wrist * .42F));
            if (firstPerson) {
                // First person stays inside Minecraft's ordinary held-item pipeline, just like
                // a sword. Only the staff model rotates around its grip while charging; no
                // custom player arm is drawn here.
                poses.mulPose(Axis.ZP.rotationDegrees(-sign * (10 - 5 * motion.lift())));
                poses.mulPose(Axis.XP.rotationDegrees(-30 - 32 * motion.lift() - 10 * motion.thrust()));
                poses.mulPose(Axis.XP.rotationDegrees(180));
            } else {
                // Keep the crown outside the shoulder silhouette during the wind-up.
                // Roll passes through zero at the strike and stays negative during recovery.
                float ready = Math.max(0, motion.roll());
                boolean nativeArm = StaffHeldContext.vanillaArm();
                float pitch = nativeArm ? -45 - 110 * motion.lift() - 6 * motion.thrust()
                        : -45 - 32 * motion.lift() - 12 * motion.thrust();
                poses.mulPose(Axis.XP.rotationDegrees(180 + pitch + (nativeArm ? 39 : 55) * ready));
                poses.mulPose(Axis.ZP.rotationDegrees(sign * (nativeArm ? 23 : 56) * ready));
            }
            poses.mulPose(Axis.YP.rotationDegrees(wrist));
            poses.scale(.58F / 16, .58F / 16, .58F / 16);
            poses.translate(0, -27.5F, 0);
        } else {
            poses.mulPose(Axis.XP.rotationDegrees(180));
            poses.mulPose(Axis.YP.rotationDegrees(-180));
            poses.translate(-.5F, 0, .5F);
            poses.scale(.95F / 16, .95F / 16, .95F / 16);
        }
        boolean glowing = chargeTime > 0;
        float chant = glowing ? motion.charge() : 0;
        float turn = sign * (mesh.turn() * chant + (float) (chargeTime * 720 % 360));
        if ((glowing || motion.thrust() > 0) && !mesh.luminousCores().isEmpty()) {
            Group pivot = mesh.luminousCores().getFirst().group();
            StaffTip.remember(poses.last(), pivot.x(), pivot.y(), pivot.z(), firstPerson);
        }
        for (Batch batch : mesh.batches()) {
            boolean animated = batch.core() || batch.group().speed() != 0;
            if (animated) {
                poses.pushPose();
                poseBatch(poses, batch, batch.core() ? 0 : seconds, chant, turn);
            }
            VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                    buffers, batch.renderType(), false, stack.hasFoil());
            PoseStack.Pose pose = poses.last();
            float[] vertices = batch.vertices();
            int batchLight = batch.emissive() && (!batch.core() || glowing) ? LightTexture.FULL_BRIGHT : light;
            int[] glow = glowing && batch.glow() != null ? batch.glow().sample(chant) : null;
            for (int i = 0; i < vertices.length; i += 32) {
                int tint = glow == null ? batch.color() : glow[i / 32];
                vertex(consumer, pose, vertices, i, tint, batchLight, overlay);
                vertex(consumer, pose, vertices, i + 8, tint, batchLight, overlay);
                vertex(consumer, pose, vertices, i + 16, tint, batchLight, overlay);
                vertex(consumer, pose, vertices, i + 24, tint, batchLight, overlay);
            }
            if (animated) poses.popPose();
        }
        poses.popPose();
    }

    private static InteractionHand resolveHand(LivingEntity holder, ItemStack stack, boolean left, boolean firstPerson) {
        if (!firstPerson && !StaffHeldContext.vanillaArm()) {
            // YSM can bind the main item to its right locator even for a left-handed player.
            // Prefer identity for identical dual-wielded staves, then allow provider copies.
            ItemStack main = holder.getMainHandItem();
            ItemStack off = holder.getOffhandItem();
            if (stack == main) return InteractionHand.MAIN_HAND;
            if (stack == off) return InteractionHand.OFF_HAND;
            boolean matchesMain = ItemStack.isSameItemSameComponents(main, stack);
            boolean matchesOff = ItemStack.isSameItemSameComponents(off, stack);
            if (matchesMain != matchesOff) return matchesMain ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        }
        HumanoidArm arm = left ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        return arm == holder.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    private static void poseBatch(PoseStack poses, Batch batch, double seconds, float chant, float turn) {
        Group group = batch.group();
        poses.translate(group.x(), group.y(), group.z());
        // Blender +Z maps to Minecraft -Y. Reduce the angle before casting to float.
        poses.mulPose(Axis.YP.rotationDegrees((float) (-seconds * group.speed() % 360.0) + (batch.core() ? turn : 0)));
        if (batch.core()) {
            float pulse = 1 + chant * .09F;
            poses.scale(pulse, pulse, pulse);
        }
        poses.translate(-group.x(), -group.y(), -group.z());
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float[] v, int i,
                               int color, int light, int overlay) {
        out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color)
                .setUv(v[i + 3], v[i + 4]).setOverlay(overlay).setLight(light)
                .setNormal(pose, v[i + 5], v[i + 6], v[i + 7]);
    }

    private static StaffMesh load(ResourceManager resources, String id) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath(
                ProgrammableStaff.MODID, "staff_meshes/" + id + ".json");
        try (Reader reader = resources.openAsReader(path)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            int format = root.get("format").getAsInt();
            if ((format != 1 && format != 2) || !root.get("id").getAsString().equals(id)) {
                throw new IOException("Unsupported mesh schema or staff ID");
            }
            Map<String, Group> groups = new HashMap<>();
            for (var entry : root.getAsJsonObject("groups").entrySet()) {
                JsonObject g = entry.getValue().getAsJsonObject();
                JsonArray p = g.getAsJsonArray("pivot");
                groups.put(entry.getKey(), new Group(p.get(0).getAsFloat(), p.get(1).getAsFloat(),
                        p.get(2).getAsFloat(), g.get("speed").getAsFloat()));
            }
            List<Batch> batches = new ArrayList<>();
            int count = 0;
            for (var value : root.getAsJsonArray("batches")) {
                JsonObject b = value.getAsJsonObject();
                String part = b.get("part").getAsString();
                Group group = groups.get(part);
                if (group == null) throw new IOException("Unknown animation group " + part);
                JsonArray data = b.getAsJsonArray("vertices");
                count += data.size();
                int stride = format == 1 ? 24 : 32;
                if (data.isEmpty() || data.size() % stride != 0 || count > 288000) {
                    throw new IOException("Invalid mesh face count");
                }
                float[] vertices = new float[data.size() / stride * 32];
                for (int i = 0; i < vertices.length; i++) {
                    // Legacy resource packs supply triangles. Duplicate C only once at load time.
                    int source = format == 2 ? i : i / 32 * 24 + (i % 32 < 24 ? i % 32 : i % 32 - 8);
                    vertices[i] = data.get(source).getAsFloat();
                    if (!Float.isFinite(vertices[i])) throw new IOException("Non-finite mesh vertex");
                }
                ResourceLocation texture = ResourceLocation.parse(b.get("texture").getAsString());
                boolean core = part.equals("core");
                boolean emissive = b.get("emissive").getAsBoolean();
                int color = (int) b.get("color").getAsLong();
                CoreGlow glow = core && emissive ? CoreGlow.from(vertices, color) : null;
                batches.add(new Batch(group, core, RenderType.entityCutoutNoCull(texture),
                        color, emissive, vertices, glow));
            }
            if (batches.isEmpty()) throw new IOException("Empty staff mesh");
            JsonObject cast = root.getAsJsonObject("cast");
            return new StaffMesh(List.copyOf(batches), batches.stream().filter(b -> b.glow() != null).toList(),
                    cast == null ? 180 : cast.get("turn").getAsFloat(),
                    cast == null ? 8 : cast.get("roll").getAsFloat());
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Cannot load staff mesh " + path, exception);
        }
    }

    private static boolean isMaterialStaff(String id) {
        return id.startsWith("material_staff_") || id.equals("sorcerer_staff")
                || id.equals("expert_staff") || id.equals("master_staff");
    }

    private static void renderThumbnail(ItemStack stack, String id, PoseStack poses,
                                        MultiBufferSource buffers, int light) {
        String name = isMaterialStaff(id) ? "material_staff/" + id
                : (id.equals("apprentice_staff_v2") ? "apprentice_staff" : id) + "_thumbnail";
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
                ProgrammableStaff.MODID, "textures/item/" + name + ".png");
        poses.pushPose();
        poses.translate(0.5F, 0.5F, 0.5F);
        poses.scale(1.05F, 1.05F, 1);
        poses.translate(-0.5F, -0.5F, 0);
        VertexConsumer out = ItemRenderer.getFoilBufferDirect(
                buffers, NeoForgeRenderTypes.getUnlitTranslucent(texture, false), false, stack.hasFoil());
        PoseStack.Pose pose = poses.last();
        thumbnailVertex(out, pose, light, 0, 0, 0, 1);
        thumbnailVertex(out, pose, light, 1, 0, 1, 1);
        thumbnailVertex(out, pose, light, 1, 1, 1, 0);
        thumbnailVertex(out, pose, light, 0, 1, 0, 0);
        poses.popPose();
    }

    private static void thumbnailVertex(VertexConsumer out, PoseStack.Pose pose, int light,
                                         float x, float y, float u, float v) {
        out.addVertex(pose, x, y, 0).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
    }

    private record Group(float x, float y, float z, float speed) { }
    private record Batch(Group group, boolean core, RenderType renderType, int color,
                         boolean emissive, float[] vertices, CoreGlow glow) { }
    private record StaffMesh(List<Batch> batches, List<Batch> luminousCores, float turn, float roll) { }
}
