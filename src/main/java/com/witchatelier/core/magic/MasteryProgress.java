package com.witchatelier.core.magic;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public final class MasteryProgress {
    private static final double[] REQUIRED_PRECISION = new double[]{50.0, 75.0, 87.5, 93.75, 96.875};
    public static final int[] STAGE_CURVE = new int[]{0, 50, 75, 88, 94, 100};
    public static final int MAX_STAGE = STAGE_CURVE.length - 1;
    public static final double MAX_TRACE_SPEED = 120.0;
    private static final double SPEED_TAU = 12.0;
    private static final double COMPLETENESS_TAU = 3.0;
    private static final int PERFECT_HAND_DRAWINGS = 1000;
    private final Map<String, Integer> symbolMastery = new LinkedHashMap<>();
    private final Map<String, Integer> handDrawings = new LinkedHashMap<>();

    public MasteryProgress() {
    }

    public MasteryProgress(Map<String, Integer> initial, Map<String, Integer> handDrawings) {
        handDrawings.forEach((symbolId, count) -> {
            String idx = normalize(symbolId);
            if (SymbolCatalog.contains(idx) && count > 0) {
                this.handDrawings.put(idx, count);
            }
        });
        if (initial != null) {
            for (Entry<String, Integer> entry : initial.entrySet()) {
                String id = normalize(entry.getKey());
                if (SymbolCatalog.contains(id)) {
                    int pct = clamp(entry.getValue(), 0, 100);
                    if (pct > 0) {
                        this.symbolMastery.put(id, pct);
                    }
                }
            }
        }
    }

    public MasteryProgress copy() {
        return new MasteryProgress(this.symbolMastery, this.handDrawings);
    }

    public Map<String, Integer> asMap() {
        return Collections.unmodifiableMap(this.symbolMastery);
    }

    public Map<String, Integer> handDrawingsMap() {
        return Collections.unmodifiableMap(this.handDrawings);
    }

    public int handDrawings(String symbolId) {
        return Math.max(this.getStage(symbolId), this.handDrawings.getOrDefault(normalize(symbolId), 0));
    }

    public boolean countHandDrawing(String symbolId, double precision) {
        String id = normalize(symbolId);
        if (SymbolCatalog.contains(id) && !(precision < REQUIRED_PRECISION[0])) {
            this.handDrawings.put(id, this.handDrawings(id) + 1);
            return true;
        } else {
            return false;
        }
    }

    public double traceSpeed(String symbolId) {
        return 120.0 * approach(this.handDrawings(symbolId), 12.0);
    }

    public double traceCompleteness(String symbolId) {
        return approach(this.handDrawings(symbolId), 3.0);
    }

    public int tracedPixels(String symbolId, int total) {
        return (int)Math.round(total * this.traceCompleteness(symbolId));
    }

    private static double approach(int count, double tau) {
        return -Math.expm1(-count / tau);
    }

    public int getPercent(String symbolId) {
        String id = normalize(symbolId);
        return this.symbolMastery.getOrDefault(id, 0);
    }

    public int getStage(String symbolId) {
        return stageForPercent(this.getPercent(symbolId));
    }

    public boolean isMastered(String symbolId) {
        return this.getPercent(symbolId) >= 100;
    }

    public boolean setPercent(String symbolId, int percent) {
        String id = normalize(symbolId);
        if (!SymbolCatalog.contains(id)) {
            return false;
        }

        int clamped = clamp(percent, 0, 100);
        if (clamped == 0) {
            this.symbolMastery.remove(id);
            this.handDrawings.remove(id);
        } else {
            this.symbolMastery.put(id, clamped);
        }

        return true;
    }

    public boolean addPercent(String symbolId, int delta) {
        String id = normalize(symbolId);
        return !SymbolCatalog.contains(id) ? false : this.setPercent(id, this.getPercent(id) + delta);
    }

    public boolean setStage(String symbolId, int stage) {
        String id = normalize(symbolId);
        if (!SymbolCatalog.contains(id)) {
            return false;
        }

        int s = clamp(stage, 0, MAX_STAGE);
        return this.setPercent(id, STAGE_CURVE[s]);
    }

    public boolean perfect(String symbolId) {
        String id = normalize(symbolId);
        if (!this.setStage(id, MAX_STAGE)) {
            return false;
        }

        this.handDrawings.merge(id, 1000, Math::max);
        return true;
    }

    public boolean reset(String symbolId) {
        return this.setPercent(symbolId, 0);
    }

    public int setAllPercent(int percent) {
        int clamped = clamp(percent, 0, 100);
        if (clamped == 0) {
            this.symbolMastery.clear();
            this.handDrawings.clear();
        } else {
            for (String id : SymbolCatalog.allIds()) {
                this.symbolMastery.put(id, clamped);
            }
        }

        return SymbolCatalog.size();
    }

    public int addAllPercent(int delta) {
        for (String id : SymbolCatalog.allIds()) {
            this.setPercent(id, this.getPercent(id) + delta);
        }

        return SymbolCatalog.size();
    }

    public int setAllStage(int stage) {
        int s = clamp(stage, 0, MAX_STAGE);
        return this.setAllPercent(STAGE_CURVE[s]);
    }

    public int resetAll() {
        this.symbolMastery.clear();
        this.handDrawings.clear();
        return SymbolCatalog.size();
    }

    public static double requiredPrecision(int stage) {
        return stage >= MAX_STAGE ? 0.0 : REQUIRED_PRECISION[Math.max(0, stage)];
    }

    public MasteryProgress.PracticeOutcome recordPractice(String symbolId, double precision) {
        String id = normalize(symbolId);
        int stage = this.getStage(id);
        double required = requiredPrecision(stage);
        if (SymbolCatalog.contains(id) && stage < MAX_STAGE && !(precision < required)) {
            this.setStage(id, stage + 1);
            return new MasteryProgress.PracticeOutcome(id, stage + 1, required, true);
        } else {
            return new MasteryProgress.PracticeOutcome(id, stage, required, false);
        }
    }

    public int masteredCount() {
        int count = 0;

        for (int pct : this.symbolMastery.values()) {
            if (pct >= 100) {
                count++;
            }
        }

        return count;
    }

    public int learnedCount() {
        return this.symbolMastery.size();
    }

    public double averagePercentAll() {
        int sum = 0;

        for (int pct : this.symbolMastery.values()) {
            sum += pct;
        }

        return (double)sum / Math.max(1, SymbolCatalog.size());
    }

    public static int stageForPercent(int percent) {
        int p = clamp(percent, 0, 100);
        int stage = 0;

        for (int i = 0; i < STAGE_CURVE.length; i++) {
            if (p >= STAGE_CURVE[i]) {
                stage = i;
            }
        }

        return stage;
    }

    private static String normalize(String id) {
        return id == null ? "" : id.toLowerCase(Locale.ROOT).trim();
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    public record PracticeOutcome(String symbolId, int stage, double required, boolean passed) {
        public boolean newlyMastered() {
            return this.passed && this.stage == MasteryProgress.MAX_STAGE;
        }
    }
}
