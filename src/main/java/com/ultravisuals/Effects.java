package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.concurrent.ThreadLocalRandom;

/** Tick-based state for all effects. Every collection is bounded. */
public final class Effects {
    public static final class Ring {
        public final Vec3 center;
        public final float radius;
        public final Module style;
        public int age;

        Ring(Vec3 center, float radius, Module style) {
            this.center = center;
            this.radius = radius;
            this.style = style;
        }
    }

    public static final int RING_LIFE = 12;
    public static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
    public static final ArrayDeque<Ring> RINGS = new ArrayDeque<>();
    public static float damageFlash;
    public static int hitMarker;
    /** What the last hit was: 0 weak, 1 normal, 2 critical. */
    public static int hitKind;
    private static ClientLevel lastLevel;
    private static boolean wasOnGround;
    private static int lastHurt;
    private static final ArrayDeque<PendingHit> PENDING_HITS = new ArrayDeque<>();

    /** A local attack is only a request; visuals wait for the server's response. */
    private static final class PendingHit {
        final LivingEntity target;
        final float healthBefore;
        final float absorptionBefore;
        final int hurtTimeBefore;
        final boolean charged;
        final boolean criticalCandidate;
        int age;
        int confirmedAt = -1;

        PendingHit(LivingEntity target, LocalPlayer player) {
            this.target = target;
            this.healthBefore = target.getHealth();
            this.absorptionBefore = target.getAbsorptionAmount();
            this.hurtTimeBefore = target.hurtTime;
            this.charged = player.getAttackStrengthScale(0.5f) > 0.9f;
            boolean sprintStoppedForThisAttack = !player.isSprinting()
                    || AutoCrit.serverSprintStoppedForCurrentAttack();
            this.criticalCandidate = charged && player.fallDistance > 0.0f
                    && !player.onGround() && player.getDeltaMovement().y < -0.01
                    && !player.onClimbable() && !player.isInWater()
                    && !player.isPassenger() && sprintStoppedForThisAttack;
        }
    }

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (level != lastLevel) {
            TRAIL.clear();
            RINGS.clear();
            damageFlash = 0;
            hitMarker = 0;
            lastHurt = 0;
            PENDING_HITS.clear();
            lastLevel = level;
        }
        if (player == null || level == null || client.isPaused()) return;

        processPendingHits(client);

        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext(); ) {
            if (++it.next().age >= RING_LIFE) it.remove();
        }
        if (hitMarker > 0) hitMarker--;
        damageFlash *= 0.85f;
        if (player.hurtTime > lastHurt) damageFlash = 1f;
        lastHurt = player.hurtTime;

        if (Modules.TRAIL.enabled && player.position().distanceToSqr(player.xo, player.yo, player.zo) > 0.002) {
            TRAIL.addLast(player.position().add(0, 0.1, 0));
        } else {
            TRAIL.pollFirst();
        }
        while (TRAIL.size() > (int) Modules.TRAIL.get("length")) TRAIL.pollFirst();

        int trailStyle = Modules.TRAIL.pick("style");
        if (Modules.TRAIL.enabled && trailStyle < 2 && !TRAIL.isEmpty()
                && player.position().distanceToSqr(player.xo, player.yo, player.zo) > 0.002) {
            Sparks.ember(new Vec3(player.xo, player.yo + 0.15, player.zo), Art.color(Modules.TRAIL, 0.5f));
        }
        if (Modules.TRAIL.enabled && trailStyle >= 2 && !TRAIL.isEmpty()
                && player.position().distanceToSqr(player.xo, player.yo, player.zo) > 0.002) {
            var particle = trailStyle == 2
                    ? new DustParticleOptions(Modules.TRAIL.argb(0) & 0xFFFFFF, 1.2f)
                    : trailStyle == 3 ? ParticleTypes.FLAME : ParticleTypes.NOTE;
            level.addParticle(particle, player.xo, player.yo + 0.15, player.zo, 0, 0.01, 0);
        }
        boolean onGround = player.onGround();
        if (Modules.JUMP.enabled && wasOnGround && !onGround && player.getDeltaMovement().y > 0) {
            Vec3 at = player.position().add(0, 0.05, 0);
            float size = Modules.JUMP.get("size");
            int style = Modules.JUMP.pick("style");
            Sparks.dust(at, size);
            Sparks.shockwave(at, Art.color(Modules.JUMP, 0), size * 1.3f);
            if (style == 2) {
                DustParticleOptions dust = new DustParticleOptions(Modules.JUMP.argb(0) & 0xFFFFFF, 1.2f);
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * 2 * i / 24;
                    level.addParticle(dust, at.x + Math.cos(a) * size, at.y, at.z + Math.sin(a) * size, 0, 0, 0);
                }
            } else {
                ring(at, size, Modules.JUMP);
                if (style == 1) ring(at, size * 0.55f, Modules.JUMP);
            }
        }
        wasOnGround = onGround;

        if (Modules.FLUID.enabled) shimmer(player, level);
    }

    private static void ring(Vec3 center, float radius, Module style) {
        if (RINGS.size() >= 24) RINGS.pollFirst();
        RINGS.addLast(new Ring(center, radius, style));
    }

    private static void shimmer(LocalPlayer player, ClientLevel level) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < (int) Modules.FLUID.get("density"); i++) {
            pos.set(player.getBlockX() + random.nextInt(-12, 13),
                    player.getBlockY() + random.nextInt(-5, 4),
                    player.getBlockZ() + random.nextInt(-12, 13));
            FluidState fluid = level.getFluidState(pos);
            if (fluid.isEmpty() || !level.getBlockState(pos.above()).isAir()) continue;
            double x = pos.getX() + random.nextDouble();
            double y = pos.getY() + fluid.getHeight(level, pos) + 0.02;
            double z = pos.getZ() + random.nextDouble();
            if (fluid.is(FluidTags.WATER)) {
                level.addParticle(new DustParticleOptions(0xBFF4FF, 0.6f), x, y, z, 0, 0, 0);
            } else if (fluid.is(FluidTags.LAVA)) {
                level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.015, 0);
            }
        }
    }

    static void attack(Minecraft client, Entity target) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null || !(target instanceof LivingEntity living)) return;

        // AttackEntityCallback runs before the server has accepted the attack.
        // Queue a snapshot and wait for server-driven hurt/health updates instead
        // of predicting a hit (or a critical) from local movement alone.
        if (PENDING_HITS.size() >= 12) PENDING_HITS.pollFirst();
        PENDING_HITS.addLast(new PendingHit(living, player));
    }

    private static void processPendingHits(Minecraft client) {
        for (Iterator<PendingHit> it = PENDING_HITS.iterator(); it.hasNext(); ) {
            PendingHit hit = it.next();
            hit.age++;

            if (hit.confirmedAt < 0) {
                boolean hurtAnimation = hit.target.hurtTime > hit.hurtTimeBefore;
                boolean healthChanged = hit.target.getHealth() < hit.healthBefore - 0.001f
                        || hit.target.getAbsorptionAmount() < hit.absorptionBefore - 0.001f;
                if (hurtAnimation || healthChanged) hit.confirmedAt = hit.age;
            }

            // Only synchronized target damage/hurt updates confirm the hit.
            // The vanilla client can predict crit particles for rejected PvP
            // attacks, so particles are deliberately not used as confirmation.
            if (hit.confirmedAt >= 0 && hit.age - hit.confirmedAt >= 2) {
                showConfirmedHit(client, hit.target, hit.charged, hit.criticalCandidate);
                it.remove();
            } else if (hit.age > 8 && hit.confirmedAt < 0) {
                // No server confirmation: miss, blocked hit, or rejected attack.
                it.remove();
            }
        }
    }

    private static void showConfirmedHit(Minecraft client, LivingEntity target,
                                         boolean charged, boolean critical) {
        if (client.level == null) return;
        hitKind = !charged ? 0 : critical ? 2 : 1;
        hitMarker = hitKind == 2 ? 12 : 9;
        boolean criticalVisual = critical && Modules.CRIT.enabled;
        Module style = criticalVisual ? Modules.CRIT : Modules.HIT;
        if (!style.enabled) return;

        Vec3 c = target.position().add(0, target.getBbHeight() * 0.6, 0);
        if (!charged) {
            Sparks.shockwave(c, 0xE0B8C0CC, 0.7f);
            return;
        }
        ring(c, target.getBbWidth() + (criticalVisual ? 0.8f : 0.3f), style);
        Sparks.impact(c, style, (int) style.get("count"), criticalVisual ? 1.3f : 0.8f, criticalVisual);
        if (criticalVisual) {
            Sparks.shockwave(target.position().add(0, 0.05, 0), Art.color(style, 0), 2);
        }
    }

    private Effects() {
    }
}
