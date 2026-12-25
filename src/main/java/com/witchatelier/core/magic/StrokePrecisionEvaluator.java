package com.witchatelier.core.magic;

import java.util.List;

/**
 * Pure-Java continuous calligraphic stroke precision evaluator (0..100).
 * Evaluates raw floating-point (u, v) samples along a mouse drag for steadiness,
 * micro-jitter, and continuity — independent of the rendered pixel grid.
 */
public final class StrokePrecisionEvaluator {
    public record Sample(double u, double v) {
    }

    private StrokePrecisionEvaluator() {
    }

    /**
     * Computes a 0..100 calligraphic precision score from continuous plane-space stroke points.
     * Smooth steady lines and intentional curves score 85-100; jittery or erratic scribbles score lower.
     */
    public static int evaluate(List<Sample> samples) {
        if (samples == null || samples.size() < 2) {
            return 85;
        }
        if (samples.size() == 2) {
            double len = dist(samples.get(0), samples.get(1));
            return len < 0.02 ? 80 : 92;
        }

        double totalLength = 0.0;
        double jitterSum = 0.0;
        int turnSamples = 0;
        int sharpReversals = 0;

        for (int i = 1; i < samples.size(); i++) {
            totalLength += dist(samples.get(i - 1), samples.get(i));
        }
        if (totalLength < 0.05) {
            return 82;
        }

        for (int i = 1; i < samples.size() - 1; i++) {
            Sample a = samples.get(i - 1);
            Sample b = samples.get(i);
            Sample c = samples.get(i + 1);
            double dx1 = b.u() - a.u();
            double dy1 = b.v() - a.v();
            double dx2 = c.u() - b.u();
            double dy2 = c.v() - b.v();
            double l1 = Math.hypot(dx1, dy1);
            double l2 = Math.hypot(dx2, dy2);
            if (l1 < 0.008 || l2 < 0.008) {
                continue;
            }
            double cos = (dx1 * dx2 + dy1 * dy2) / (l1 * l2);
            cos = Math.max(-1.0, Math.min(1.0, cos));
            double angle = Math.acos(cos); // 0 = straight, PI = sharp reversal
            turnSamples++;
            if (angle > 2.25) {
                sharpReversals++;
            }
            // Small intentional bends (< 35 deg) are natural calligraphy; sudden micro-zigzags penalize smoothness
            double excess = Math.max(0.0, angle - 0.55);
            jitterSum += excess;
        }

        if (turnSamples == 0) {
            return 94;
        }

        double meanExcess = jitterSum / turnSamples;
        double reversalRatio = sharpReversals / (double) turnSamples;
        double rawScore = 98.0 - (meanExcess * 28.0) - (reversalRatio * 42.0);
        // Reward deliberate strokes longer than half a block slightly
        if (totalLength >= 0.5) {
            rawScore += 2.0;
        }
        return Math.max(25, Math.min(100, (int) Math.round(rawScore)));
    }

    private static double dist(Sample a, Sample b) {
        return Math.hypot(b.u() - a.u(), b.v() - a.v());
    }
}
