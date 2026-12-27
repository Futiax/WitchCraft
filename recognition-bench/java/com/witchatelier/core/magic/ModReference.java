package com.witchatelier.core.magic;

import com.witchatelier.core.magic.reading.SymbolReader;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

/** Reads single symbols with the mod's own compiled code. Started by the bench, which sends one drawing per line. */
public final class ModReference {
    private record Drawing(int side, int[] pixels) {
        private static Drawing parse(String line) {
            String[] parts = line.split(" ");
            return new Drawing(Integer.parseInt(parts[0]), IntStream.range(0, parts[1].length()).filter(i -> parts[1].charAt(i) == '1').toArray());
        }

        private String read() {
            long start = System.nanoTime();
            SymbolReader.Read read = SymbolReader.alone(this.pixels, this.side);
            double micros = (System.nanoTime() - start) / 1000.0;
            return String.format(Locale.ROOT, "%s %.4f %.1f", read == null ? "-" : read.symbolId(), read == null ? 0.0 : read.score(), micros);
        }
    }

    public static void main(String[] args) throws Exception {
        List<Drawing> drawings;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
            drawings = in.lines().map(Drawing::parse).toList();
        }
        SymbolReader.prepare();
        // Java is slow until it has compiled what it runs, which a game that has been open for a while has done
        long warm = System.nanoTime() + (long) (Double.parseDouble(args[1]) * 1e9);
        for (int i = 0; System.nanoTime() < warm; i++) {
            drawings.get(i % drawings.size()).read();
        }
        String[] out = new String[drawings.size()];
        AtomicInteger next = new AtomicInteger();
        Thread[] threads = new Thread[Integer.parseInt(args[0])];
        for (int t = 0; t < threads.length; t++) {
            threads[t] = new Thread(() -> {
                for (int i = next.getAndIncrement(); i < out.length; i = next.getAndIncrement()) {
                    out[i] = drawings.get(i).read();
                }
            });
            threads[t].start();
        }
        for (Thread t : threads) {
            t.join();
        }
        System.out.println(String.join("\n", out));
    }
}
