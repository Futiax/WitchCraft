package com.witchatelier.mc.magic.spell;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * What a seal under the feet does to the one who wears it. Applied by the wearer's own game, which decides where a player goes.
 *
 * @param right   speed it aims for, in blocks per tick and seen by the wearer
 * @param ceiling height over the ground at which it eases off, or 0 if it never does
 */
public record SoleThrust(float right, float up, float forward, float ceiling) {
    public static final SoleThrust NONE = new SoleThrust(0.0F, 0.0F, 0.0F, 0.0F);
    public static final StreamCodec<ByteBuf, SoleThrust> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, SoleThrust::right, ByteBufCodecs.FLOAT, SoleThrust::up,
            ByteBufCodecs.FLOAT, SoleThrust::forward, ByteBufCodecs.FLOAT, SoleThrust::ceiling, SoleThrust::new);

    private static final double SHARE = 0.35;
    /** What one can do with one's arms and weight in the air, per tick. */
    private static final double STEERING = 0.03;
    private static final double GRAVITY = 0.08;
    /** Share of the speed that air takes back at each tick from someone lying in it. */
    private static final double DRAG = 0.1;

    public boolean isNone() {
        return this.right == 0.0F && this.up == 0.0F && this.forward == 0.0F;
    }

    /** Whether it holds its wearer up well enough to fly on it. */
    public boolean canGlide() {
        return this.up > 0.1F;
    }

    /** Unit vector it pushes along when its wearer lies in the air, head first where they look: what was up is now ahead. */
    public Vec3 lying(float yaw, float pitch) {
        return right(yaw).scale(this.right).add(Vec3.directionFromRotation(pitch, yaw).scale(this.up))
                .add(Vec3.directionFromRotation(pitch + 90.0F, yaw).scale(this.forward)).normalize();
    }

    /**
     * One tick of flying that way. The same push as upright, where it makes up for gravity and drag; but now it is up to
     * the wearer to point enough of it upwards.
     */
    public Vec3 fly(Vec3 speed, float yaw, float pitch, double height) {
        double full = Math.sqrt(this.right * this.right + this.up * this.up + this.forward * this.forward);
        double ease = this.ceiling > 0.0F ? Math.clamp((this.ceiling - height) / 1.5, 0.0, 1.0) : 1.0;
        return speed.scale(1.0 - DRAG).add(lying(yaw, pitch).scale((GRAVITY + DRAG * full) * ease));
    }

    /** Unit vector to the right of someone looking that way. */
    public static Vec3 right(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.cos(angle), 0.0, -Math.sin(angle));
    }

    public static Vec3 forward(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.sin(angle), 0.0, Math.cos(angle));
    }

    /**
     * One tick of it.
     *
     * @param height over the ground
     * @param aside  wish of the wearer to go left (1) or right (-1), and {@code ahead} forward or back
     */
    public Vec3 apply(Vec3 speed, float yaw, double height, double aside, double ahead) {
        double ease = this.ceiling > 0.0F && this.up > 0.0F ? Math.clamp((this.ceiling - height) / 1.5, 0.0, 1.0) : 1.0;
        Vec3 wanted = right(yaw).scale(this.right).add(forward(yaw).scale(this.forward)).add(0.0, this.up * ease, 0.0);
        Vec3 now = speed.add(right(yaw).scale(-aside * STEERING)).add(forward(yaw).scale(ahead * STEERING));
        if (wanted.lengthSqr() < 1.0E-6) {
            return now;
        }
        Vec3 way = wanted.normalize();
        double missing = wanted.length() - now.dot(way);
        return missing > 0.0 ? now.add(way.scale(missing * SHARE)) : now;
    }
}
