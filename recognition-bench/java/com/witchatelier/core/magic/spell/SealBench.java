package com.witchatelier.core.magic.spell;

import com.witchatelier.core.magic.SymbolCatalog;
import com.witchatelier.core.magic.SymbolShapes;
import com.witchatelier.core.magic.SymbolTrace;
import com.witchatelier.core.magic.Turn;
import com.witchatelier.core.magic.reading.SymbolReader;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/** Gives the bench the reference spells of the mod, and reads whole seals with the mod's own {@link SealReader}. */
public final class SealBench {
    private static final StringBuilder OUT = new StringBuilder();

    /** One line per ring and per symbol, in ink pixels from the middle of the drawing. */
    private static void describe(SealSketch sketch, int u, int v) {
        write("ring %d %d %d", u, v, sketch.radius());
        if (sketch.sigil() != null) {
            symbol("sigil", sketch.sigil(), sketch.size(), 0, u, v);
        }
        for (SealSketch.Placed sign : sketch.signs()) {
            int place = Turn.of(sign.place(), sign.of());
            int direction = switch (sign.facing()) {
                case INWARDS -> place + 2 * Turn.QUARTER;
                case OUTWARDS -> place;
                case SIDEWAYS -> place + Turn.QUARTER;
                case SLANTED -> place + 3 * Turn.QUARTER / 2;
                case TOGETHER -> Turn.QUARTER;
                case UPWARDS -> 0;
                case DOWNWARDS -> 2 * Turn.QUARTER;
            };
            boolean down = Arrays.stream(SpellSign.values()).anyMatch(s -> s.symbolId().equals(sign.id()) && s.pointsDown());
            int distance = (int) (sketch.radius() * sign.far());
            symbol("sign", sign.id(), sign.size(), Turn.wrap(direction + (down ? 2 * Turn.QUARTER : 0)),
                    u + (int) Math.round(distance * Turn.u(place)), v + (int) Math.round(distance * Turn.v(place)));
        }
        for (SealSketch.Nested inner : sketch.nested()) {
            describe(inner.sketch(), u + inner.u(), v + inner.v());
        }
    }

    /** With the box that its pixels take there. */
    private static void symbol(String role, String id, int size, int angle, int u, int v) {
        List<SymbolTrace.Pixel> pixels = SymbolTrace.at(id, size, angle);
        double minU = pixels.stream().mapToInt(SymbolTrace.Pixel::u).min().orElseThrow();
        double maxU = pixels.stream().mapToInt(SymbolTrace.Pixel::u).max().orElseThrow();
        double minV = pixels.stream().mapToInt(SymbolTrace.Pixel::v).min().orElseThrow();
        double maxV = pixels.stream().mapToInt(SymbolTrace.Pixel::v).max().orElseThrow();
        write("%s %s %.1f %.1f %.6f %.1f", role, id, u + (minU + maxU) / 2.0, v + (minV + maxV) / 2.0, Turn.radians(angle), Math.max(maxU - minU, maxV - minV));
    }

    private static void write(String format, Object... values) {
        OUT.append(String.format(Locale.ROOT, format, values)).append('\n');
    }

    /** Each seal read: its middle, its side, its sigil, then its signs and how far each is turned, all from the corner of the drawing. */
    private static String read(boolean[] ink, int width) {
        long start = System.nanoTime();
        List<Seal> seals = SealReader.read(ink, width, ink.length / width);
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "%.1f", (System.nanoTime() - start) / 1000.0));
        for (Seal seal : seals) {
            String sigil = seal.element() == null || seal.element() == SpellElement.BEARER ? "-" : seal.element().symbolId();
            line.append(String.format(Locale.ROOT, " seal %.1f %.1f %.1f %s", seal.centerU(), seal.centerV(), seal.side(), sigil));
            for (Seal.Sign sign : seal.signs()) {
                line.append(String.format(Locale.ROOT, " sign %s %.1f %.1f %.4f", sign.type() == SpellSign.EXPANSION && sign.dirV() > 0.0 ? SymbolShapes.MIRRORED_EXPANSION : sign.type().symbolId(), sign.u(), sign.v(),
                        Math.atan2(sign.dirU(), -sign.dirV()) + (sign.type().pointsDown() ? Math.PI : 0.0)));
            }
        }
        return line.toString();
    }

    /** Every drawing in pixels, one per line: its symbol, its size, then its rows. */
    private static void drawings() {
        Stream.concat(SymbolCatalog.allIds().stream(), Stream.of(SymbolShapes.MIRRORED_EXPANSION, SymbolShapes.FLIPPED_RAIN)).forEach(id -> {
            for (int version = 0; version < SymbolShapes.SCALES.size(); version++) {
                SymbolShapes.Pixels art = SymbolShapes.versions(id).get(version);
                OUT.append(id).append(' ').append(SymbolShapes.SCALES.get(version));
                for (int y = 0; y < art.height(); y++) {
                    OUT.append(' ');
                    for (int x = 0; x < art.width(); x++) {
                        OUT.append(art.isSet(x, y) ? '#' : '.');
                    }
                }
                OUT.append('\n');
            }
        });
        // These two have no strokes of their own: they get the mask that stands for them, at any size
        for (String id : List.of(SymbolShapes.MIRRORED_EXPANSION, SymbolShapes.FLIPPED_RAIN)) {
            OUT.append(id).append(" 0");
            for (int cell = 0; cell < SymbolShapes.SIZE * SymbolShapes.SIZE; cell++) {
                OUT.append(cell % SymbolShapes.SIZE == 0 ? " " : "").append(SymbolShapes.isSet(id, cell % SymbolShapes.SIZE, cell / SymbolShapes.SIZE) ? '#' : '.');
            }
            OUT.append('\n');
        }
        System.out.print(OUT);
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("drawings")) {
            drawings();
            return;
        }
        if (args[0].equals("spells")) {
            for (ReferenceSpell spell : ReferenceSpell.ALL) {
                write("spell %s", spell.id());
                describe(spell.sketch(), 0, 0);
                OUT.append("trace");
                spell.sketch().trace().forEach(p -> OUT.append(' ').append(p.u()).append(' ').append(p.v()));
                OUT.append('\n');
            }
            System.out.print(OUT);
            return;
        }
        List<String[]> lines;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
            lines = in.lines().map(l -> l.split(" ")).toList();
        }
        SymbolReader.prepare();
        long warm = System.nanoTime() + (long) (Double.parseDouble(args[2]) * 1e9);
        for (int i = 0; System.nanoTime() < warm; i++) {
            read(ink(lines.get(i % lines.size())), Integer.parseInt(lines.get(i % lines.size())[0]));
        }
        String[] out = new String[lines.size()];
        AtomicInteger next = new AtomicInteger();
        Thread[] threads = new Thread[Integer.parseInt(args[1])];
        for (int t = 0; t < threads.length; t++) {
            threads[t] = new Thread(() -> {
                for (int i = next.getAndIncrement(); i < out.length; i = next.getAndIncrement()) {
                    out[i] = read(ink(lines.get(i)), Integer.parseInt(lines.get(i)[0]));
                }
            });
            threads[t].start();
        }
        for (Thread t : threads) {
            t.join();
        }
        System.out.println(String.join("\n", out));
    }

    private static boolean[] ink(String[] line) {
        boolean[] ink = new boolean[line[1].length()];
        for (int i = 0; i < ink.length; i++) {
            ink[i] = line[1].charAt(i) == '1';
        }
        return ink;
    }
}
