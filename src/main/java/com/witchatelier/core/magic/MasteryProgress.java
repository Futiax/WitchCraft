package com.witchatelier.core.magic;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java learning progression state for Witch Hat Atelier symbols.
 * <p>
 * A stage is passed by drawing the symbol precisely enough, one stage per drawing:
 * {@code 50% -> 75% -> 87.5% -> 93.75% -> 96.875%}.
 * <p>
 * Apart from stages, every good drawing made by hand trains the hand to trace the symbol alone. Its speed and the part
 * of the symbol it remembers both follow {@code A * (1 - exp(-drawings / tau))}: quick gains at first, and a limit
 * that is approached but never reached.
 */
public final class MasteryProgress {
    /** Precision (0..100) a drawing needs to pass from stage {@code i} to {@code i + 1}. */
    private static final double[] REQUIRED_PRECISION = {50.0, 75.0, 87.5, 93.75, 96.875};
    /** Mastery percentage stored for each stage. */
    public static final int[] STAGE_CURVE = {0, 50, 75, 88, 94, 100};
    public static final int MAX_STAGE = STAGE_CURVE.length - 1;
    /** Limit of the tracing speed, in ink pixels per second. */
    public static final double MAX_TRACE_SPEED = 120.0;
    /** Number of drawings by hand after which 63% of the limit is reached. */
    private static final double SPEED_TAU = 12.0;
    private static final double COMPLETENESS_TAU = 3.0;
    /** Enough drawings for speed and completeness to be at their limit, rounding aside. */
    public static final int PERFECT_HAND_DRAWINGS = 1000;

    /**
     * @param stage    stage after the drawing
     * @param required precision that was needed to pass; 0 if the symbol was already mastered
     */
    public record PracticeOutcome(String symbolId, int stage, double required, boolean passed) {
        public boolean newlyMastered() {
            return this.passed && this.stage == MAX_STAGE;
        }
    }

    private final Map<String, Integer> symbolMastery = new LinkedHashMap<>();
    /** Good drawings made by hand, for each symbol. */
    private final Map<String, Integer> handDrawings = new LinkedHashMap<>();

    public MasteryProgress() {
    }

    public MasteryProgress(Map<String, Integer> initial, Map<String, Integer> handDrawings) {
        handDrawings.forEach((symbolId, count) -> {
            String id = normalize(symbolId);
            if (SymbolCatalog.contains(id) && count > 0) {
                this.handDrawings.put(id, count);
            }
        });
        if (initial != null) {
            for (Map.Entry<String, Integer> entry : initial.entrySet()) {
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

    /** Good drawings made by hand. Each stage took at least one, even if it was passed before they were counted. */
    public int handDrawings(String symbolId) {
        return Math.max(getStage(symbolId), this.handDrawings.getOrDefault(normalize(symbolId), 0));
    }

    /** Counts a drawing made by hand, if it resembles the symbol enough to teach anything. */
    public boolean countHandDrawing(String symbolId, double precision) {
        String id = normalize(symbolId);
        if (!SymbolCatalog.contains(id) || precision < REQUIRED_PRECISION[0]) {
            return false;
        }
        this.handDrawings.put(id, handDrawings(id) + 1);
        return true;
    }

    /** Pixels per second when the symbol is traced from the codex. */
    public double traceSpeed(String symbolId) {
        return speedAfter(handDrawings(symbolId));
    }

    /** Part of the symbol (0..1) the hand can trace alone. */
    public double traceCompleteness(String symbolId) {
        return completenessAfter(handDrawings(symbolId));
    }

    /** How many of the symbol's pixels get traced: 0 until it was drawn by hand once, all of them after enough practice. */
    public int tracedPixels(String symbolId, int total) {
        return (int) Math.round(total * traceCompleteness(symbolId));
    }

    /** Pixels per second for something drawn that many times. */
    public static double speedAfter(int drawings) {
        return MAX_TRACE_SPEED * approach(drawings, SPEED_TAU);
    }

    /** Part of it (0..1) the hand remembers. */
    public static double completenessAfter(int drawings) {
        return approach(drawings, COMPLETENESS_TAU);
    }

    private static double approach(int count, double tau) {
        return -Math.expm1(-count / tau);
    }

    public int getPercent(String symbolId) {
        String id = normalize(symbolId);
        return this.symbolMastery.getOrDefault(id, 0);
    }

    public int getStage(String symbolId) {
        return stageForPercent(getPercent(symbolId));
    }

    public boolean isMastered(String symbolId) {
        return getPercent(symbolId) >= 100;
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
        if (!SymbolCatalog.contains(id)) {
            return false;
        }
        return setPercent(id, getPercent(id) + delta);
    }

    public boolean setStage(String symbolId, int stage) {
        String id = normalize(symbolId);
        if (!SymbolCatalog.contains(id)) {
            return false;
        }
        int s = clamp(stage, 0, MAX_STAGE);
        return setPercent(id, STAGE_CURVE[s]);
    }

    /** Last stage, and a hand trained enough to trace the whole symbol at full speed. */
    public boolean perfect(String symbolId) {
        String id = normalize(symbolId);
        if (!setStage(id, MAX_STAGE)) {
            return false;
        }
        this.handDrawings.merge(id, PERFECT_HAND_DRAWINGS, Math::max);
        return true;
    }

    public boolean reset(String symbolId) {
        return setPercent(symbolId, 0);
    }

    /**
     * Wildcard (*) helper: applies an exact percentage to all catalogued symbols.
     */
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

    /**
     * Wildcard (*) helper: adds a percentage delta to all catalogued symbols.
     */
    public int addAllPercent(int delta) {
        for (String id : SymbolCatalog.allIds()) {
            setPercent(id, getPercent(id) + delta);
        }
        return SymbolCatalog.size();
    }

    /**
     * Wildcard (*) helper: sets all symbols to a stage (0..5).
     */
    public int setAllStage(int stage) {
        int s = clamp(stage, 0, MAX_STAGE);
        return setAllPercent(STAGE_CURVE[s]);
    }

    public int resetAll() {
        this.symbolMastery.clear();
        this.handDrawings.clear();
        return SymbolCatalog.size();
    }

    /** Precision needed to leave the given stage, or 0 at the last one. */
    public static double requiredPrecision(int stage) {
        return stage >= MAX_STAGE ? 0.0 : REQUIRED_PRECISION[Math.max(0, stage)];
    }

    /** Passes the next stage if the drawing is precise enough. A failed drawing never costs anything. */
    public PracticeOutcome recordPractice(String symbolId, double precision) {
        String id = normalize(symbolId);
        int stage = getStage(id);
        double required = requiredPrecision(stage);
        if (!SymbolCatalog.contains(id) || stage >= MAX_STAGE || precision < required) {
            return new PracticeOutcome(id, stage, required, false);
        }
        setStage(id, stage + 1);
        return new PracticeOutcome(id, stage + 1, required, true);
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
        return sum / (double) Math.max(1, SymbolCatalog.size());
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
}
