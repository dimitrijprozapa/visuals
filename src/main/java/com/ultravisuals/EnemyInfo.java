package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Armour durability and totems of the player being looked at: only what the server sends and the eye can see. */
public final class EnemyInfo {
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<UUID, Integer> POPS = new HashMap<>();
    private static Object level;
    private static Player target;
    private static long seen;

    /** Entity event 35 is a used totem, 3 is a death. */
    public static void event(Entity entity, byte id) {
        sameWorld(Minecraft.getInstance());
        if (!(entity instanceof Player p)) return;
        if (id == 35) POPS.merge(p.getUUID(), 1, Integer::sum);
        if (id == 3) POPS.remove(p.getUUID());
    }

    private static void sameWorld(Minecraft client) {
        if (client.level == level) return;
        level = client.level;
        target = null;
        POPS.clear();
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g, int accent) {
        sameWorld(client);
        boolean armor = Modules.ENEMY_ARMOR.enabled, totems = Modules.ENEMY_TOTEMS.enabled;
        if (!Modules.premiumUnlocked || (!armor && !totems)) return;

        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 from = client.player.getEyePosition(partial);
        Vec3 to = from.add(client.player.getViewVector(partial).scale(32));
        double best = Double.MAX_VALUE;
        for (Player p : client.level.players()) {
            if (p == client.player || !p.isAlive() || p.isSpectator() || p.isInvisible()
                    || AutoTpa.isFriend(p.getName().getString())) continue;
            var hit = p.getBoundingBox().inflate(0.2).clip(from, to);
            if (hit.isEmpty() || !client.player.hasLineOfSight(p)) continue;
            double d = from.distanceToSqr(hit.get());
            if (d < best) {
                best = d;
                target = p;
                seen = System.currentTimeMillis();
            }
        }
        if (target == null || !target.isAlive() || System.currentTimeMillis() - seen > 3000) return;

        int x = g.guiWidth() / 2 + 20, y = g.guiHeight() / 2 + 14;
        int height = 16 + (armor ? 30 : 0) + (totems ? 24 : 0);
        Hud.panel(g, x, y, 112, height, accent);
        g.text(client.font, target.getName().getString(), x + 7, y + 5, 0xFFFFFFFF);
        int row = y + 16;
        if (armor) {
            for (int i = 0; i < ARMOR.length; i++) {
                ItemStack stack = target.getItemBySlot(ARMOR[i]);
                if (stack.isEmpty()) continue;
                int at = x + 6 + i * 26;
                g.item(stack, at + 4, row);
                if (!stack.isDamageableItem()) continue;
                int left = 100 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
                int color = left > 50 ? 0xFF55FF55 : left > 20 ? 0xFFFFDD44 : 0xFFFF5555;
                g.centeredText(client.font, left + "%", at + 12, row + 18, color);
            }
            row += 30;
        }
        if (totems) {
            int held = (target.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0)
                    + (target.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0);
            g.text(client.font, Lang.t("Тотемів у руках: ") + held, x + 7, row, 0xFFFFDD66);
            g.text(client.font, Lang.t("Вибито: ") + POPS.getOrDefault(target.getUUID(), 0), x + 7, row + 11, 0xFFFFDD66);
        }
    }

    private EnemyInfo() {
    }
}
