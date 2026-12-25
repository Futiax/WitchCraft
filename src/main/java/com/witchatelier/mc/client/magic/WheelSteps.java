package com.witchatelier.mc.client.magic;

/**
 * Turns wheel movement into whole steps. Touchpads and precise wheels send many small movements where a plain wheel
 * sends one notch: they add up to a step, and steps that must stay readable are spaced out.
 */
public final class WheelSteps {
    /** A new gesture does not inherit what was left of the last one. */
    private static final long FORGET_AFTER = 400;

    private Object target;
    private double pending;
    private long lastMove;
    private long lastStep;

    /**
     * @param target  what is being scrolled; changing it starts over
     * @param amount  movement, 1 for a notch
     * @param spacing least time between two steps
     * @param now     current time; all times are in milliseconds
     * @return -1, 0 or 1
     */
    public int move(Object target, double amount, long spacing, long now) {
        if (!target.equals(this.target) || now - this.lastMove > FORGET_AFTER || amount * this.pending < 0.0) {
            if (!target.equals(this.target)) {
                this.lastStep = now - spacing;
            }
            this.pending = 0.0;
            this.target = target;
        }
        this.lastMove = now;
        // Never more than one step in store, so that nothing keeps scrolling after the gesture
        this.pending = Math.clamp(this.pending + amount, -1.0, 1.0);
        // Not exactly 1: small movements do not always add up to it
        if (Math.abs(this.pending) < 0.999 || now - this.lastStep < spacing) {
            return 0;
        }
        int step = (int) Math.signum(this.pending);
        this.pending = 0.0;
        this.lastStep = now;
        return step;
    }
}
