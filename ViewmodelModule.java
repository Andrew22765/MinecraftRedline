package com.redline.visuals.modules;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.redline.visuals.config.RedlineConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;

/**
 * First-person-only item/arm transforms. This module does not alter reach,
 * attack timing, hit registration, packets, or server-side player state.
 */
public final class ViewmodelModule {
    private static HumanoidArm previousMainArm;
    private static boolean capturedMainArm;

    private ViewmodelModule() {}

    public static void tick(Minecraft client) {
        if (client == null || client.options == null) return;
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (!cfg.viewmodelEnabled) {
            restore(client);
            return;
        }

        if (!capturedMainArm) {
            previousMainArm = client.options.mainHand().get();
            capturedMainArm = true;
        }
        HumanoidArm preferred = "LEFT".equalsIgnoreCase(cfg.leadingHand)
                ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        if (client.options.mainHand().get() != preferred) {
            client.options.mainHand().set(preferred);
        }
    }

    public static void restore(Minecraft client) {
        if (client != null && capturedMainArm && previousMainArm != null) {
            client.options.mainHand().set(previousMainArm);
        }
        capturedMainArm = false;
        previousMainArm = null;
    }

    public static void apply(PoseStack pose, InteractionHand hand, ItemStack stack,
                             float swingProgress) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if (!cfg.viewmodelEnabled) return;

        boolean main = hand == InteractionHand.MAIN_HAND;
        float screenSide = ("LEFT".equalsIgnoreCase(cfg.leadingHand) ? -1.0f : 1.0f)
                * (main ? 1.0f : -1.0f);
        float x = main ? cfg.mainHandX : cfg.offHandX;
        float y = main ? cfg.mainHandY : cfg.offHandY;
        float z = main ? cfg.mainHandZ : cfg.offHandZ;
        float rx = main ? cfg.mainHandRotX : cfg.offHandRotX;
        float ry = main ? cfg.mainHandRotY : cfg.offHandRotY;
        float rz = main ? cfg.mainHandRotZ : cfg.offHandRotZ;
        float scale = main ? cfg.mainHandScale : cfg.offHandScale;

        pose.translate(x * screenSide, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(rx));
        pose.mulPose(Axis.YP.rotationDegrees(ry * screenSide));
        pose.mulPose(Axis.ZP.rotationDegrees(rz * screenSide));
        pose.scale(scale, scale, scale);

        applySwing(pose, stack, swingProgress, screenSide, cfg);
    }

    private static void applySwing(PoseStack pose, ItemStack stack, float swingProgress,
                                   float screenSide, RedlineConfig.Data cfg) {
        if (swingProgress <= 0.0001f || cfg.handSwingPower <= 0.0001f) return;
        String style = styleFor(cfg, itemKey(stack));
        if ("VANILLA".equals(style)) return;

        float phase = clamp(swingProgress * cfg.handSwingSpeed, 0.0f, 1.0f);
        float wave = (float) Math.sin(phase * Math.PI);
        float power = cfg.handSwingPower;
        switch (style) {
            case "SMOOTH" -> {
                pose.mulPose(Axis.ZP.rotationDegrees(screenSide * 17.0f * wave * power));
                pose.mulPose(Axis.XP.rotationDegrees(-8.0f * wave * power));
            }
            case "SLIDE" -> pose.translate(screenSide * 0.16f * wave * power, 0.0, -0.035f * wave * power);
            case "SPIN" -> pose.mulPose(Axis.ZP.rotationDegrees(screenSide * 220.0f * phase * power));
            case "OLD_1_7" -> {
                pose.mulPose(Axis.ZP.rotationDegrees(screenSide * 58.0f * wave * power));
                pose.mulPose(Axis.XP.rotationDegrees(-24.0f * wave * power));
                pose.translate(0.0, -0.025f * wave * power, 0.045f * wave * power);
            }
            case "PUNCH" -> {
                pose.translate(0.0, 0.0, -0.22f * wave * power);
                pose.mulPose(Axis.XP.rotationDegrees(-21.0f * wave * power));
            }
            default -> { }
        }
    }

    public static String itemKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "EMPTY";
        if (stack.getItem() instanceof SwordItem) return "SWORD";
        if (stack.getItem() instanceof AxeItem) return "AXE";
        if (stack.getItem() instanceof PickaxeItem) return "PICKAXE";
        if (stack.getItem() instanceof BowItem) return "BOW";
        return "EMPTY";
    }

    public static String styleFor(RedlineConfig.Data cfg, String item) {
        return switch (item == null ? "EMPTY" : item.toUpperCase()) {
            case "SWORD" -> cfg.swingSwordStyle;
            case "AXE" -> cfg.swingAxeStyle;
            case "PICKAXE" -> cfg.swingPickaxeStyle;
            case "BOW" -> cfg.swingBowStyle;
            default -> cfg.swingEmptyStyle;
        };
    }

    public static void setStyle(String item, String style) {
        String normalized = normalizeStyle(style);
        if (normalized == null) throw new IllegalArgumentException("Unknown swing style: " + style);
        RedlineConfig.Data cfg = RedlineConfig.get();
        switch (item == null ? "ALL" : item.toUpperCase()) {
            case "SWORD" -> cfg.swingSwordStyle = normalized;
            case "AXE" -> cfg.swingAxeStyle = normalized;
            case "PICKAXE" -> cfg.swingPickaxeStyle = normalized;
            case "BOW" -> cfg.swingBowStyle = normalized;
            case "EMPTY", "HAND", "FIST" -> cfg.swingEmptyStyle = normalized;
            case "ALL" -> {
                cfg.swingSwordStyle = normalized;
                cfg.swingAxeStyle = normalized;
                cfg.swingPickaxeStyle = normalized;
                cfg.swingBowStyle = normalized;
                cfg.swingEmptyStyle = normalized;
            }
            default -> throw new IllegalArgumentException("Item must be sword, axe, pickaxe, bow, empty or all");
        }
        RedlineConfig.save();
    }

    public static String normalizeStyle(String style) {
        if (style == null) return null;
        String value = style.toUpperCase().replace('-', '_').replace('.', '_').replace(' ', '_');
        return switch (value) {
            case "VANILLA", "SMOOTH", "SLIDE", "SPIN", "OLD_1_7", "PUNCH" -> value;
            default -> null;
        };
    }

    public static void selectHand(String hand) {
        String value = hand == null ? "MAIN" : hand.toUpperCase();
        if (!value.equals("MAIN") && !value.equals("OFF")) throw new IllegalArgumentException("Hand must be main or off");
        RedlineConfig.get().viewmodelSelectedHand = value;
        RedlineConfig.save();
    }

    public static void setScale(String hand, float scale) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        float safe = clamp(scale, 0.3f, 2.0f);
        if ("MAIN".equalsIgnoreCase(hand)) cfg.mainHandScale = safe;
        else if ("OFF".equalsIgnoreCase(hand)) cfg.offHandScale = safe;
        else throw new IllegalArgumentException("Hand must be main or off");
        RedlineConfig.save();
    }

    public static void setSwingSpeed(float value) {
        RedlineConfig.get().handSwingSpeed = clamp(value, 0.1f, 3.0f);
        RedlineConfig.save();
    }

    public static void setSwingPower(float value) {
        RedlineConfig.get().handSwingPower = clamp(value, 0.0f, 3.0f);
        RedlineConfig.save();
    }

    public static void adjustSelectedScale(float amount) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        if ("OFF".equalsIgnoreCase(cfg.viewmodelSelectedHand)) {
            cfg.offHandScale = clamp(cfg.offHandScale + amount, 0.3f, 2.0f);
        } else {
            cfg.mainHandScale = clamp(cfg.mainHandScale + amount, 0.3f, 2.0f);
        }
        RedlineConfig.save();
    }

    public static void adjustSelectedPosition(char axis, float amount) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        boolean off = "OFF".equalsIgnoreCase(cfg.viewmodelSelectedHand);
        switch (Character.toLowerCase(axis)) {
            case 'x' -> { if (off) cfg.offHandX = clamp(cfg.offHandX + amount, -1, 1); else cfg.mainHandX = clamp(cfg.mainHandX + amount, -1, 1); }
            case 'y' -> { if (off) cfg.offHandY = clamp(cfg.offHandY + amount, -1, 1); else cfg.mainHandY = clamp(cfg.mainHandY + amount, -1, 1); }
            case 'z' -> { if (off) cfg.offHandZ = clamp(cfg.offHandZ + amount, -1, 1); else cfg.mainHandZ = clamp(cfg.mainHandZ + amount, -1, 1); }
            default -> throw new IllegalArgumentException("Axis must be x, y or z");
        }
        RedlineConfig.save();
    }

    public static void adjustSelectedRotation(char axis, float amount) {
        RedlineConfig.Data cfg = RedlineConfig.get();
        boolean off = "OFF".equalsIgnoreCase(cfg.viewmodelSelectedHand);
        switch (Character.toLowerCase(axis)) {
            case 'x' -> { if (off) cfg.offHandRotX = clamp(cfg.offHandRotX + amount, -180, 180); else cfg.mainHandRotX = clamp(cfg.mainHandRotX + amount, -180, 180); }
            case 'y' -> { if (off) cfg.offHandRotY = clamp(cfg.offHandRotY + amount, -180, 180); else cfg.mainHandRotY = clamp(cfg.mainHandRotY + amount, -180, 180); }
            case 'z' -> { if (off) cfg.offHandRotZ = clamp(cfg.offHandRotZ + amount, -180, 180); else cfg.mainHandRotZ = clamp(cfg.mainHandRotZ + amount, -180, 180); }
            default -> throw new IllegalArgumentException("Axis must be x, y or z");
        }
        RedlineConfig.save();
    }

    public static void cycleCurrentStyle(Minecraft client) {
        if (client == null || client.player == null) return;
        RedlineConfig.Data cfg = RedlineConfig.get();
        InteractionHand selected = "OFF".equalsIgnoreCase(cfg.viewmodelSelectedHand)
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        String key = itemKey(client.player.getItemInHand(selected));
        String current = styleFor(cfg, key);
        String[] values = {"VANILLA", "SMOOTH", "SLIDE", "SPIN", "OLD_1_7", "PUNCH"};
        int index = 0;
        for (int i = 0; i < values.length; i++) if (values[i].equals(current)) index = i;
        setStyle(key, values[(index + 1) % values.length]);
    }

    public static void reset() {
        RedlineConfig.Data cfg = RedlineConfig.get();
        cfg.leadingHand = "RIGHT";
        cfg.viewmodelSelectedHand = "MAIN";
        cfg.mainHandX = cfg.mainHandY = cfg.mainHandZ = 0.0f;
        cfg.mainHandRotX = cfg.mainHandRotY = cfg.mainHandRotZ = 0.0f;
        cfg.mainHandScale = 1.0f;
        cfg.offHandX = cfg.offHandY = cfg.offHandZ = 0.0f;
        cfg.offHandRotX = cfg.offHandRotY = cfg.offHandRotZ = 0.0f;
        cfg.offHandScale = 1.0f;
        cfg.swingSwordStyle = cfg.swingAxeStyle = cfg.swingPickaxeStyle = "VANILLA";
        cfg.swingBowStyle = cfg.swingEmptyStyle = "VANILLA";
        cfg.handSwingSpeed = 1.0f;
        cfg.handSwingPower = 1.0f;
        RedlineConfig.save();
        Minecraft client = Minecraft.getInstance();
        if (client != null) tick(client);
    }

    private static float clamp(float value, float min, float max) {
        if (!Float.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }
}
