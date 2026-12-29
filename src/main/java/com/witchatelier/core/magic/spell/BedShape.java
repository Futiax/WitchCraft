package com.witchatelier.core.magic.spell;

/**
 * Proportions of the soft bed that a cloud makes out of the ground, see {@code reference/BED_OF_SAND.md}. The canon shows
 * what it looks like but gives no figure: these are choices, that the test mod can change while the game runs.
 *
 * @param width   radius of the dome, for a ring of radius 1
 * @param columns signs of Columns that raise it by one block
 * @param share   share of each block of the ground that it may take, from 0 to 1
 * @param grains  grains in a block of it, packed by Convergence: about a thousandth of what a block of the ground holds
 * @param packing how many times more room the same grains take without Convergence
 * @param spread  seconds that it takes to form
 * @param sink    how far one sinks into it, from 0 to 3; one step more without Convergence
 */
public record BedShape(double width, double columns, double share, double grains, double packing, double spread, double sink) {
    public static final BedShape DEFAULT = new BedShape(2.0, 2.0, 0.5, 4.0, 2.0, 2.5, 2.0);
    /** However much matter there is, for the sake of the server. */
    public static final int MOST_BLOCKS = 4096;

    private static volatile BedShape now = DEFAULT;

    public static BedShape now() {
        return now;
    }

    public static void set(BedShape shape) {
        now = shape;
    }

    /**
     * A dome over the seal: half an ellipsoid.
     *
     * @param blocks how many it would like to be made of
     * @param each   grains in each of them
     */
    public record Dome(double radius, double height, int blocks, int each) {
        /** 1 on its surface, less inside. @param away from its axis @param up from the ground */
        public double at(double away, double up) {
            return Math.hypot(away / this.radius, up / this.height);
        }

        /** How many blocks that much matter makes: with too little of it, the dome is smaller but looks the same. */
        public int blocksOutOf(long grains) {
            return (int) Math.min(Math.min(this.blocks, MOST_BLOCKS), grains / this.each);
        }

        /** Size of a dome of that many blocks, compared to this one. */
        public double scale(int blocks) {
            return Math.cbrt((double) blocks / this.blocks);
        }

        public long grains() {
            return (long) this.blocks * this.each;
        }
    }

    /** @param ring radius of the ring that holds the whole spell, in blocks */
    public Dome dome(double ring, int columnSigns, boolean packed) {
        double looser = packed ? 1.0 : Math.cbrt(this.packing);
        double radius = Math.max(1.0, ring * this.width) * looser;
        double height = Math.max(1.0, columnSigns / this.columns) * looser;
        int blocks = (int) Math.max(1, Math.round(2.0 / 3.0 * Math.PI * radius * radius * height));
        return new Dome(radius, height, blocks, (int) Math.max(1, Math.round(packed ? this.grains : this.grains / this.packing)));
    }
}
