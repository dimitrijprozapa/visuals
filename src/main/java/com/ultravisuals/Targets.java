package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/** Decides which entities may be drawn and whether walls may be ignored. */
public final class Targets {
    /** True only in a private singleplayer world. */
    public static boolean throughWalls(Minecraft client) {
        IntegratedServer server = client.getSingleplayerServer();
        return server != null && !server.isPublished();
    }

    /**
     * Health of a player as exactly as the client can know it. Servers that hide the real value
     * from the game data usually print it under the name or in the Tab list.
     */
    static float health(Minecraft client, LivingEntity e) {
        int from = Modules.HEALTH.pick("from");
        if (from != 1 && e instanceof Player) {
            Float shown = shown(client, e, DisplaySlot.BELOW_NAME, from == 2);
            if (shown == null && from == 0) shown = shown(client, e, DisplaySlot.LIST, false);
            if (shown != null) return shown;
        }
        return e.getHealth();
    }

    private static Float shown(Minecraft client, LivingEntity e, DisplaySlot slot, boolean any) {
        Scoreboard board = client.level.getScoreboard();
        Objective objective = board.getDisplayObjective(slot);
        if (objective == null || !(any || looksLikeHealth(objective))) return null;
        ReadOnlyScoreInfo score = board.getPlayerScoreInfo(e, objective);
        return score == null ? null : (float) score.value();
    }

    private static boolean looksLikeHealth(Objective objective) {
        if (objective.getRenderType() == ObjectiveCriteria.RenderType.HEARTS) return true;
        String title = (objective.getName() + " " + objective.getDisplayName().getString())
                .toLowerCase(java.util.Locale.ROOT);
        return java.util.stream.Stream.of("❤", "♥", "health", "hp", "хп", "здоров").anyMatch(title::contains);
    }

    public static boolean visible(Minecraft client, LivingEntity e) {
        if (e == client.player || !e.isAlive() || e.isSpectator()) return false;
        Module f = Modules.TARGETS;
        boolean wanted = (e instanceof Player && f.on("players")) || (e instanceof Mob && f.on("mobs"));
        float range = f.get("range");
        if (!wanted || client.player.distanceToSqr(e) > range * range) return false;
        // On servers and LAN: only what the player could actually see.
        return throughWalls(client) || (!e.isInvisible() && !e.isDiscrete() && client.player.hasLineOfSight(e));
    }

    private Targets() {
    }
}
