package com.witchatelier.mc.magic.spell;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

public record SoleThrust(float right, float up, float forward, float ceiling) {
    public static final SoleThrust NONE = new SoleThrust(0.0F, 0.0F, 0.0F, 0.0F);
    public static final StreamCodec<ByteBuf, SoleThrust> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.FLOAT,
        SoleThrust::right,
        ByteBufCodecs.FLOAT,
        SoleThrust::up,
        ByteBufCodecs.FLOAT,
        SoleThrust::forward,
        ByteBufCodecs.FLOAT,
        SoleThrust::ceiling,
        SoleThrust::new
    );
    private static final double SHARE = 0.35;
    private static final double STEERING = 0.03;

    public boolean isNone() {
        return this.right == 0.0F && this.up == 0.0F && this.forward == 0.0F;
    }

    public static Vec3 right(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.cos(angle), 0.0, -Math.sin(angle));
    }

    public static Vec3 forward(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.sin(angle), 0.0, Math.cos(angle));
    }

    public Vec3 apply(Vec3 speed, float yaw, double height, double aside, double ahead) {
        double ease = this.ceiling > 0.0F && this.up > 0.0F ? Math.clamp((this.ceiling - height) / 1.5, 0.0, 1.0) : 1.0;
        Vec3 wanted = right(yaw).scale(this.right).add(forward(yaw).scale(this.forward)).add(0.0, this.up * ease, 0.0);
        Vec3 now = speed.add(right(yaw).scale(-aside * 0.03)).add(forward(yaw).scale(ahead * 0.03));
        if (wanted.lengthSqr() < 1.0E-6) {
            return now;
        }

        Vec3 way = wanted.normalize();
        double missing = wanted.length() - now.dot(way);
        return missing > 0.0 ? now.add(way.scale(missing * 0.35)) : now;
    }
}
