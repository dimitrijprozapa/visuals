package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Responsive triggerbot with a strict server-side critical-only path. */
public final class AutoCrit {
    private static boolean attackSentThisCharge;
    private static boolean restoreSprintNextTick;
    private static boolean waitingForCriticalSprintStop;
    private static LivingEntity sprintStopTarget;
    private static boolean serverSprintStoppedForCurrentAttack;
    private static LivingEntity activeAuraTarget;
    private static LivingEntity pendingAuraTarget;
    private static int auraSwitchTicks;
    // Aiming is changed at END_CLIENT_TICK. Hold the attack until a normal
    // movement packet has had a full tick to carry that rotation to the server.
    private static LivingEntity rotationSyncTarget;
    private static long rotationSyncTick = Long.MIN_VALUE;
    private static float rotationSyncYaw;
    private static float rotationSyncPitch;

    static boolean serverSprintStoppedForCurrentAttack() {
        return serverSprintStoppedForCurrentAttack;
    }

    static void tick(Minecraft client) {
        Module module = Modules.AUTO_CRIT;
        LocalPlayer player = client.player;

        if (player == null) {
            resetState();
            return;
        }

        // Restore the player's toggled sprint one tick after a critical attack.
        // The client sprint state is intentionally left alone while the server
        // receives STOP_SPRINTING -> ATTACK in a reliable packet order.
        if (restoreSprintNextTick) {
            if (player.isSprinting()) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
            restoreSprintNextTick = false;
        }

        boolean auraEnabled = Modules.KILLAURA.enabled && !Modules.locked(Modules.KILLAURA);
        if ((!module.enabled && !auraEnabled) || client.level == null || client.gameMode == null) {
            cancelPendingSprintStop(player);
            attackSentThisCharge = false;
            activeAuraTarget = null;
            pendingAuraTarget = null;
            auraSwitchTicks = 0;
            resetRotationSync();
            return;
        }

        float charge = player.getAttackStrengthScale(0.0f);
        if (charge < 1.0f) attackSentThisCharge = false;

        if (client.isPaused() || client.gui.screen() != null) {
            cancelPendingSprintStop(player);
            resetRotationSync();
            return;
        }

        // Optional KillAura: select the nearest allowed visible target in range,
        // without requiring the crosshair to be over that entity. When disabled,
        // retain the original crosshair-based triggerbot behavior.
        boolean killAura = auraEnabled;
        LivingEntity target;
        if (killAura) {
            LivingEntity candidate = findAuraTarget(client, player, Modules.KILLAURA);
            target = resolveAuraTarget(candidate, Modules.KILLAURA);
        } else if (module.enabled && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living) {
            target = living;
        } else {
            target = null;
        }
        if (target == null || !target.isAlive()) {
            cancelPendingSprintStop(player);
            resetRotationSync();
            return;
        }

        // Original triggerbot filter applies only to crosshair mode. KillAura
        // has its own explicit player/mob switches below.
        if (!killAura && module.pick("targets") == 0 && !(target instanceof Mob)) {
            cancelPendingSprintStop(player);
            return;
        }
        if (target instanceof Player other && AutoTpa.isFriend(other.getName().getString())) {
            cancelPendingSprintStop(player);
            return;
        }
        if (target == player || player.isSpectator() || player.isUsingItem()) {
            cancelPendingSprintStop(player);
            return;
        }
        // Optional visible rotations: smooth mode turns over several ticks; snap mode
        // aligns immediately. The server still decides whether the attack is valid.
        if (killAura) {
            if (!rotateAura(player, target, Modules.KILLAURA)) {
                cancelPendingSprintStop(player);
                return;
            }
            // Do not send the attack in the same client tick that changed yaw/pitch.
            // This lets the normal movement packet reach the server first.
            if (!rotationHasReachedServer(client, player, target, Modules.KILLAURA)) {
                cancelPendingSprintStop(player);
                return;
            }
        } else {
            resetRotationSync();
        }

        int attackMode = killAura ? Modules.KILLAURA.pick("attack_mode") : module.pick("attack_mode");
        boolean criticalOnly = killAura ? attackMode == 1 : attackMode == 0;
        boolean criticalWindow = player.fallDistance > 0.12f && !player.onGround()
                && player.getDeltaMovement().y < -0.08
                && !player.onClimbable() && !player.isInWater() && !player.isPassenger();

        if (criticalOnly) {
            // A critical strike is impossible while grounded. Never spend the
            // cooldown on a fallback/ordinary hit: simply wait for a valid
            // descending jump window, even while toggle-sprint is enabled and
            // the player is circling a target.
            if (!criticalWindow || charge < 1.0f || attackSentThisCharge) {
                cancelPendingSprintStop(player);
                return;
            }

            if (!waitingForCriticalSprintStop) {
                // Always explicitly stop sprinting on the server, even when the
                // local sprint-toggle keeps the client flag active. Wait until
                // the next client tick before attacking so STOP_SPRINTING is
                // processed before the attack packet arrives.
                sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING);
                waitingForCriticalSprintStop = true;
                sprintStopTarget = target;
                return;
            }

            if (sprintStopTarget != target) {
                cancelPendingSprintStop(player);
                return;
            }

            // The critical window and target are checked again on this tick.
            // Only this branch can attack in critical-only mode.
            serverSprintStoppedForCurrentAttack = true;
            try {
                client.gameMode.attack(player, target);
            } finally {
                serverSprintStoppedForCurrentAttack = false;
            }
            player.swing(InteractionHand.MAIN_HAND);
            attackSentThisCharge = true;
            waitingForCriticalSprintStop = false;
            sprintStopTarget = null;
            restoreSprintNextTick = player.isSprinting();
            return;
        }

        // Mixed mode keeps its previous responsive behavior: ordinary hits are
        // allowed unless a sprint-jump is being prepared or is already airborne.
        cancelPendingSprintStop(player);
        boolean sprinting = player.isSprinting();
        boolean preparingSprintJump = sprinting && (client.options.keyJump.isDown() || !player.onGround());
        if (preparingSprintJump && !criticalWindow) return;
        if (charge < 1.0f || attackSentThisCharge) return;

        if (sprinting) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING);
        serverSprintStoppedForCurrentAttack = sprinting;
        try {
            client.gameMode.attack(player, target);
        } finally {
            serverSprintStoppedForCurrentAttack = false;
        }
        player.swing(InteractionHand.MAIN_HAND);
        if (sprinting) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
        attackSentThisCharge = true;
    }


    private static LivingEntity findAuraTarget(Minecraft client, LocalPlayer player, Module module) {
        // Use the real entity-interaction attribute and a small safety margin.
        // A configured range larger than the player's server reach only causes
        // rejected attacks, so never select targets outside the vanilla reach.
        double attributeReach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        if (!Double.isFinite(attributeReach) || attributeReach <= 0.0) attributeReach = 3.0;
        double range = Math.min(module.get("range"), Math.max(0.0, attributeReach - 0.08));
        double rangeSqr = range * range;
        Vec3 eyePosition = player.getEyePosition();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3 look = player.getViewVector(1.0f).normalize();

        for (var raw : client.level.entitiesForRendering()) {
            if (!(raw instanceof LivingEntity candidate) || candidate == player
                    || !candidate.isAlive() || candidate.isSpectator() || candidate.isInvisible()) {
                continue;
            }
            if (candidate instanceof Player) {
                if (!module.on("players")) continue;
                if (AutoTpa.isFriend(candidate.getName().getString())) continue;
            } else if (candidate instanceof Mob) {
                if (!module.on("mobs")) continue;
            } else {
                continue;
            }

            // Distance to the nearest point on the actual hitbox is more
            // accurate than distance between entity origins, especially for
            // large mobs and when players are moving around each other.
            double distanceSqr = candidate.getBoundingBox().distanceToSqr(eyePosition);
            if (distanceSqr > rangeSqr) continue;
            if (module.on("visible_only") && !player.hasLineOfSight(candidate)) continue;

            double score;
            switch (module.pick("priority")) {
                case 1 -> score = candidate.getHealth(); // lowest health first
                case 2 -> {
                    Vec3 toTarget = candidate.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
                    score = 1.0 - look.dot(toTarget); // smallest view angle first
                }
                default -> score = distanceSqr; // nearest target first
            }
            if (score < bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }

    private static boolean rotateAura(LocalPlayer player, LivingEntity target, Module module) {
        int mode = module.pick("rotation");
        if (mode == 0) return true;

        double dx = target.getX() - player.getX();
        double dy = target.getEyeY() - player.getEyeY();
        double dz = target.getZ() - player.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float wantedYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float wantedPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.max(0.001, horizontal)));
        float yawDelta = wrapDegrees(wantedYaw - player.getYRot());
        float pitchDelta = wantedPitch - player.getXRot();

        if (mode == 1) {
            player.setYRot(wantedYaw);
            player.setXRot(wantedPitch);
            return true;
        }

        float maxStep = 18.0f;
        player.setYRot(player.getYRot() + clamp(yawDelta, -maxStep, maxStep));
        player.setXRot(player.getXRot() + clamp(pitchDelta, -maxStep, maxStep));
        return Math.abs(wrapDegrees(wantedYaw - player.getYRot())) <= 2.5f
                && Math.abs(wantedPitch - player.getXRot()) <= 2.5f;
    }

    private static boolean rotationHasReachedServer(Minecraft client, LocalPlayer player,
                                                     LivingEntity target, Module module) {
        // Rotation disabled means the user is choosing manual aim. Keep that
        // mode intact; enabled rotations must be synchronized first.
        if (module.pick("rotation") == 0) {
            resetRotationSync();
            return true;
        }

        long now = client.level.getGameTime();
        if (rotationSyncTarget != target) {
            rememberRotation(target, now, player);
            return false;
        }

        // If target movement required another meaningful turn, wait for that
        // updated rotation to be included in the next regular movement packet.
        if (Math.abs(wrapDegrees(player.getYRot() - rotationSyncYaw)) > 2.0f
                || Math.abs(player.getXRot() - rotationSyncPitch) > 2.0f) {
            rememberRotation(target, now, player);
            return false;
        }
        return now > rotationSyncTick;
    }

    private static void rememberRotation(LivingEntity target, long tick, LocalPlayer player) {
        rotationSyncTarget = target;
        rotationSyncTick = tick;
        rotationSyncYaw = player.getYRot();
        rotationSyncPitch = player.getXRot();
    }

    private static void resetRotationSync() {
        rotationSyncTarget = null;
        rotationSyncTick = Long.MIN_VALUE;
    }

    private static float wrapDegrees(float value) {
        value %= 360.0f;
        if (value >= 180.0f) value -= 360.0f;
        if (value < -180.0f) value += 360.0f;
        return value;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static LivingEntity resolveAuraTarget(LivingEntity candidate, Module module) {
        if (candidate == null) {
            activeAuraTarget = null;
            pendingAuraTarget = null;
            auraSwitchTicks = 0;
            return null;
        }
        if (candidate == activeAuraTarget) {
            pendingAuraTarget = null;
            auraSwitchTicks = 0;
            return activeAuraTarget;
        }
        if (candidate != pendingAuraTarget) {
            pendingAuraTarget = candidate;
            auraSwitchTicks = Math.round(module.get("switch_delay"));
        }
        if (auraSwitchTicks > 0) {
            auraSwitchTicks--;
            return null;
        }
        activeAuraTarget = pendingAuraTarget;
        pendingAuraTarget = null;
        return activeAuraTarget;
    }

    private static void cancelPendingSprintStop(LocalPlayer player) {
        if (waitingForCriticalSprintStop) {
            // If the player still has sprint enabled locally, undo the pending
            // server-side stop. Do not force sprint back on after the user turns it off.
            if (player.isSprinting()) {
                sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
            }
            waitingForCriticalSprintStop = false;
            sprintStopTarget = null;
        }
    }

    private static void sendSprintCommand(LocalPlayer player, ServerboundPlayerCommandPacket.Action action) {
        player.connection.send(new ServerboundPlayerCommandPacket(player, action));
    }

    private static void resetState() {
        attackSentThisCharge = false;
        restoreSprintNextTick = false;
        waitingForCriticalSprintStop = false;
        sprintStopTarget = null;
        serverSprintStoppedForCurrentAttack = false;
        activeAuraTarget = null;
        pendingAuraTarget = null;
        auraSwitchTicks = 0;
        resetRotationSync();
    }

    private AutoCrit() {}
}
