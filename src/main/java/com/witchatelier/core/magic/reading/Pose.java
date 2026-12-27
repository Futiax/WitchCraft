package com.witchatelier.core.magic.reading;

import java.util.Arrays;

/**
 * Where a symbol lies on a drawing: it may be moved, turned and resized as a whole, but not deformed. So its angles
 * and the ratios between its lengths are those of the reference, whatever its place, direction and size.
 *
 * @param a the turn and the size as a complex number, {@code a + ib}; 1 is a symbol 100 pixels wide that stands up
 * @param u where the corner of the symbol's page goes
 */
public record Pose(double a, double b, double u, double v) {
    /** The one that takes a point of the symbol to a point of the drawing, for a given turn and size. */
    static Pose taking(double x, double y, double toU, double toV, double a, double b) {
        return new Pose(a, b, toU - (a * x - b * y), toV - (b * x + a * y));
    }

    double toU(double x, double y) {
        return this.a * x - this.b * y + this.u;
    }

    double toV(double x, double y) {
        return this.b * x + this.a * y + this.v;
    }

    double scale() {
        return Math.hypot(this.a, this.b);
    }

    /** Clockwise, in radians. */
    public double angle() {
        return Math.atan2(this.b, this.a);
    }

    /** On a drawing {@code factor} times larger, whose corner is there. */
    Pose enlarged(double factor, double left, double top) {
        return new Pose(this.a * factor, this.b * factor, this.u * factor + left, this.v * factor + top);
    }

    /** Pairs of points, one of the symbol and one of the drawing, and the pose that brings them closest together. */
    static final class Pairs {
        private double[] all = new double[720];
        private int size;

        void add(double x, double y, double u, double v) {
            if (this.size + 4 > this.all.length) {
                this.all = Arrays.copyOf(this.all, 2 * this.all.length);
            }
            this.all[this.size++] = x;
            this.all[this.size++] = y;
            this.all[this.size++] = u;
            this.all[this.size++] = v;
        }

        /** Least squares; null if the points say nothing of it. */
        Pose fit() {
            int n = this.size / 4;
            if (n < 2) {
                return null;
            }
            double mx = 0.0;
            double my = 0.0;
            double mu = 0.0;
            double mv = 0.0;
            for (int i = 0; i < this.size; i += 4) {
                mx += this.all[i];
                my += this.all[i + 1];
                mu += this.all[i + 2];
                mv += this.all[i + 3];
            }
            mx /= n;
            my /= n;
            mu /= n;
            mv /= n;
            double along = 0.0;
            double across = 0.0;
            double spread = 0.0;
            for (int i = 0; i < this.size; i += 4) {
                double x = this.all[i] - mx;
                double y = this.all[i + 1] - my;
                double u = this.all[i + 2] - mu;
                double v = this.all[i + 3] - mv;
                along += x * u + y * v;
                across += x * v - y * u;
                spread += x * x + y * y;
            }
            return spread < 1.0E-9 || along * along + across * across < 1.0E-18 ? null : taking(mx, my, mu, mv, along / spread, across / spread);
        }
    }
}
