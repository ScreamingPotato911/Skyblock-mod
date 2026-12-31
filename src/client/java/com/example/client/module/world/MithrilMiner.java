package com.example.client.module.world;

import java.util.concurrent.ThreadLocalRandom;

import com.example.client.module.Feature;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MithrilMiner extends Feature {

    private final Setting mode = modeSetting(
            "Mode", "All", "Gray", "Blue", "Cyan", "Green"
    );

    // Search
    private final Setting radius = setting("Radius", 6, 2, 16);
    // Tenths of a block: 45 = 4.5 blocks
    private final Setting reach = setting("Reach x10", 45, 10, 60);

    // Aim point: how much of the block can be used (0 = always the middle)
    private final Setting aimSpread = setting("Aim Spread %", 70, 0, 95);
    private final Setting aimTries = setting("Aim Tries", 12, 1, 40);

    // Rotation
    private final Setting minTime = setting("Min Turn ms", 180, 50, 2000);
    private final Setting maxTime = setting("Max Turn ms", 500, 50, 2000);
    // Tenths: 20 = curve 2.0
    private final Setting minCurve = setting("Min Curve x10", 20, 10, 80);
    private final Setting maxCurve = setting("Max Curve x10", 50, 10, 80);
    // Degrees off before a finished turn is corrected
    private final Setting tolerance = setting("Aim Tolerance", 2, 1, 10);

    private final SmoothRotation rotation = new SmoothRotation();

    private BlockPos target;
    private Vec3 aimPoint;

    public MithrilMiner() {
        super("MithrilMiner", "World");
    }

    @Override
    public void tick(Minecraft client) {
        if (!isEnabled() || client.player == null || client.level == null) {
            reset();
            return;
        }

        boolean newAim = false;

        // Drop the target if it was mined or is no longer the right block.
        if (target != null && !isWantedBlock(client, target)) {
            reset();
        }

        // Something got in the way, or we moved: try another point on it.
        if (target != null && !canHit(client, target, aimPoint)) {
            aimPoint = findAimPoint(client, target);
            newAim = true;

            if (aimPoint == null) {
                reset();
            }
        }

        if (target == null) {
            findTarget(client);
            newAim = true;
        }

        if (target == null) {
            rotation.stop();
            return;
        }

        rotateToPoint(client, aimPoint, newAim);
        rotation.tick(client);
    }

    /** Sets target and aimPoint to the closest block that can be hit. */
    private void findTarget(Minecraft client) {
        BlockPos playerPos = client.player.blockPosition();
        Vec3 eye = client.player.getEyePosition();

        double bestDistance = Double.MAX_VALUE;
        int range = radius.value;

        for (int x = -range; x <= range; x++) {
            for (int y = -range; y <= range; y++) {
                for (int z = -range; z <= range; z++) {

                    BlockPos pos = playerPos.offset(x, y, z);

                    if (!isWantedBlock(client, pos)) {
                        continue;
                    }

                    double distance = eye.distanceToSqr(Vec3.atCenterOf(pos));

                    if (distance >= bestDistance) {
                        continue;
                    }

                    Vec3 point = findAimPoint(client, pos);

                    if (point != null) {
                        bestDistance = distance;
                        target = pos.immutable();
                        aimPoint = point;
                    }
                }
            }
        }
    }

    private boolean isWantedBlock(Minecraft client, BlockPos pos) {
        if (!client.level.hasChunkAt(pos)) {
            return false;
        }

        Block block = client.level.getBlockState(pos).getBlock();

        return switch (mode.display()) {
            case "Gray" -> block == Blocks.WOOL.gray();
            case "Blue" -> block == Blocks.WOOL.lightBlue();
            case "Cyan" -> block == Blocks.WOOL.cyan();
            case "Green" -> block == Blocks.WOOL.lime();
            default ->
                    block == Blocks.WOOL.gray()
                            || block == Blocks.WOOL.lightBlue()
                            || block == Blocks.WOOL.cyan()
                            || block == Blocks.WOOL.lime();
        };
    }

    /** Returns a random visible, reachable point on the block, or null. */
    private Vec3 findAimPoint(Minecraft client, BlockPos pos) {
        ThreadLocalRandom random = ThreadLocalRandom.current();

        // Distance from the middle of the block, at most 0.475
        double spread = aimSpread.value / 200.0;

        for (int i = 0; i < aimTries.value; i++) {
            double offsetX = spread > 0 ? random.nextDouble(-spread, spread) : 0;
            double offsetY = spread > 0 ? random.nextDouble(-spread, spread) : 0;
            double offsetZ = spread > 0 ? random.nextDouble(-spread, spread) : 0;

            Vec3 point = Vec3.atCenterOf(pos).add(offsetX, offsetY, offsetZ);

            if (canHit(client, pos, point)) {
                return point;
            }
        }

        return null;
    }

    /** True if the first block on the way to the point is this one, in reach. */
    private boolean canHit(Minecraft client, BlockPos pos, Vec3 point) {
        Vec3 eye = client.player.getEyePosition();

        BlockHitResult hit = client.level.clip(new ClipContext(
                eye,
                point,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                client.player
        ));

        double maxReach = reach.value / 10.0;

        return hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(pos)
                && eye.distanceToSqr(hit.getLocation()) <= maxReach * maxReach;
    }

    private void rotateToPoint(Minecraft client, Vec3 point, boolean newAim) {
        Vec3 eye = client.player.getEyePosition();

        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;

        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

        float yawError = Math.abs(wrapDegrees(yaw - client.player.getYRot()));
        float pitchError = Math.abs(pitch - client.player.getXRot());

        boolean offTarget = yawError > tolerance.value
                || pitchError > tolerance.value;

        // Restarting every tick would keep progress at 0, so only start
        // for a new aim point, or when a finished turn is no longer on it.
        if (newAim || (!rotation.isActive() && offTarget)) {
            rotation.rotateTo(
                    client,
                    yaw,
                    pitch,
                    randomBetween(minTime.value, maxTime.value),
                    randomBetween(minCurve.value, maxCurve.value) / 10.0,
                    randomBetween(minCurve.value, maxCurve.value) / 10.0
            );
        }
    }

    // Also works if Min is set higher than Max.
    private static int randomBetween(int a, int b) {
        return ThreadLocalRandom.current()
                .nextInt(Math.min(a, b), Math.max(a, b) + 1);
    }

    private static float wrapDegrees(float angle) {
        angle %= 360.0f;

        if (angle >= 180.0f) angle -= 360.0f;
        if (angle < -180.0f) angle += 360.0f;

        return angle;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private void reset() {
        target = null;
        aimPoint = null;
        rotation.stop();
    }

    @Override
    public void onDisable(Minecraft client) {
        reset();
    }

    /** Rotation with a given duration and easing curve f(x). */
    private static final class SmoothRotation {

        private float startYaw;
        private float startPitch;

        private float targetYaw;
        private float targetPitch;

        private long startTime;
        private long duration;

        private boolean active;

        private double yawCurve;
        private double pitchCurve;

        void rotateTo(Minecraft client, float yaw, float pitch,
                      long duration, double yawCurve, double pitchCurve) {
            startYaw = client.player.getYRot();
            startPitch = client.player.getXRot();

            // Take the shortest way around.
            targetYaw = startYaw + wrapDegrees(yaw - startYaw);
            targetPitch = clamp(pitch, -90.0f, 90.0f);

            this.duration = duration;
            this.yawCurve = yawCurve;
            this.pitchCurve = pitchCurve;

            startTime = System.currentTimeMillis();
            active = true;
        }

        void tick(Minecraft client) {
            if (!active) {
                return;
            }

            long elapsed = System.currentTimeMillis() - startTime;
            double progress = Math.min(1.0, (double) elapsed / duration);

            client.player.setYRot(
                    interpolate(startYaw, targetYaw, ease(progress, yawCurve))
            );
            client.player.setXRot(
                    interpolate(startPitch, targetPitch, ease(progress, pitchCurve))
            );

            if (progress >= 1.0) {
                active = false;
            }
        }

        // f(x) = x^c / (x^c + (1 - x)^c), an S-curve from 0 to 1
        private double ease(double x, double curve) {
            double a = Math.pow(x, curve);
            double b = Math.pow(1.0 - x, curve);

            if (a + b == 0.0) {
                return x;
            }

            return a / (a + b);
        }

        private float interpolate(float start, float end, double progress) {
            return (float) (start + (end - start) * progress);
        }

        boolean isActive() {
            return active;
        }

        void stop() {
            active = false;
        }
    }
}