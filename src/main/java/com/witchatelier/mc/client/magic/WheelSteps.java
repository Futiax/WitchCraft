package com.witchatelier.mc.client.magic;

final class WheelSteps {
    private static final long FORGET_AFTER = 400L;
    private Object target;
    private double pending;
    private long lastMove;
    private long lastStep;

    int move(Object target, double amount, long spacing, long now) {
        if (!target.equals(this.target) || now - this.lastMove > 400L || amount * this.pending < 0.0) {
            if (!target.equals(this.target)) {
                this.lastStep = now - spacing;
            }

            this.pending = 0.0;
            this.target = target;
        }

        this.lastMove = now;
        this.pending = Math.clamp(this.pending + amount, -1.0, 1.0);
        if (!(Math.abs(this.pending) < 0.999) && now - this.lastStep >= spacing) {
            int step = (int)Math.signum(this.pending);
            this.pending = 0.0;
            this.lastStep = now;
            return step;
        } else {
            return 0;
        }
    }
}
