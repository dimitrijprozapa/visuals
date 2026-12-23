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

/** Decides which entities may be drawn and whether walls may be ignored. */
public final class Targets {
    /** True only in a private singleplayer world. */
    public static boolean throughWalls(Minecraft client) {
        IntegratedServer server = client.getSingleplayerServer();
        return server != null && !server.isPublished();
    }

    /** Health from the game, or the number the server shows under a player's name. */
    static float health(Minecraft client, LivingEntity e) {
        if (Modules.HEALTH.pick("source") == 1 && e instanceof Player) {
            Scoreboard board = client.level.getScoreboard();
            Objective below = board.getDisplayObjective(DisplaySlot.BELOW_NAME);
            if (below != null) {
                ReadOnlyScoreInfo score = board.getPlayerScoreInfo(e, below);
                if (score != null) return score.value();
            }
        }
        return e.getHealth();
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
