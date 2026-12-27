package com.witchatelier.core.magic.reading;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Finds which pieces of ink make which symbols inside a ring. Two symbols must be strictly more than one pixel apart:
 * what is closer belongs to the same one.
 */
final class RingReader {
    /** Above this, some ink is no symbol. See {@link InkPage.Fit#bad}. */
    static final double WORST = 0.32;
    /** Farther apart than this share of the ring's radius, two pieces of ink are not in the same symbol. */
    private static final double GAP = 0.2;
    /** Worth of each pixel in symbols that leave no doubt: 1.3 is a perfect drawing. */
    private static final double CLEAN = 1.2;
    /** Below this, a group is looked at again, symbol by symbol. */
    private static final double POOR = 0.75;
    /** Reading by erasing must account for this share of the ink, or it sees symbols in any scribble. */
    private static final double ENOUGH = 0.85;
    /** Two symbols that touch do so in a place or two. One cut out of a scribble touches the rest all around. */
    private static final int CONTACTS = 2;
    /** Symbols less sure than this are not kept in the end; more is asked in a group mostly left unexplained. */
    private static final double SURE = 0.4;
    private static final double SURER = 0.65;
    private static final double HALF = 0.5;
    /** Symbols that fit equally well, give or take this: then the one that the ring already has is more likely. */
    private static final double DOUBT = 0.1;
    /** How much better a symbol must fit to be believed when it stands askew, for each radian. */
    private static final double UPRIGHT = 0.4;
    /** Same as {@link #DOUBT}, for a symbol and itself once turned. */
    private static final double TURNED = 0.25;
    /** Smaller than this share of the radius, a symbol fits in any scribble; more is asked of one cut out of other ink. */
    private static final double SMALLEST = 0.05;
    private static final double TINY = 0.12;
    private static final double TINY_PIXELS = 7.0;
    /** A forgotten stroke leaves more missing, but no ink unexplained: then this much may be missing. */
    private static final double LOOSE = 0.38;
    private static final double LOOSE_ALONE = 0.95;
    /** Symbols erased in turn from the same ink. */
    private static final int DEEP = 3;

    /** @param good how sure it is, 0 to 1 */
    private record Other(SymbolStrokes symbol, Pose pose, double good) {
    }

    /**
     * @param others symbols that fit almost as well
     * @param turned the same symbol turned another way, when it fits almost as well
     */
    record Found(SymbolStrokes symbol, Pose pose, int[] pixels, double u, double v, double good, List<Other> others, List<Other> turned) {
    }

    /** @param worth the ink read, weighted by how sure it is */
    private record Group(int[] pixels, double worth, List<Found> found, int read) {
    }

    private final int width;
    private final double centerU;
    private final double centerV;
    private final double radius;
    /** Which pixels are part of what is being cut into pieces. */
    private final boolean[] marked;
    /** The same groups of ink come back again and again. */
    private final Map<Long, List<Found>> known = new HashMap<>();
    private final Map<Long, List<Group>> erased = new HashMap<>();

    RingReader(int width, int height, double centerU, double centerV, double radius) {
        this.width = width;
        this.centerU = centerU;
        this.centerV = centerV;
        this.radius = radius;
        this.marked = new boolean[width * height];
    }

    List<Found> read(int[] pixels) {
        List<Found> all = new ArrayList<>();
        for (Group group : all(parts(pixels), DEEP)) {
            // In a group that is mostly a riddle, the bits that look like something are luck
            double limit = group.read() < HALF * group.pixels().length ? SURER : SURE;
            group.found().stream().filter(f -> f.good() >= limit).forEach(all::add);
        }
        return settled(all);
    }

    /** Signs mostly come in several: in doubt, one is the same as two others at its distance from the middle. */
    private List<Found> settled(List<Found> all) {
        List<Found> sure = all.stream().filter(f -> f.others().isEmpty()).toList();
        return all.stream().map(this::straightened).map(f -> {
            double far = fromCenter(f.u(), f.v());
            if (far < 0.25 * this.radius || alike(f.symbol(), far, sure) > 0) {
                return f;
            }
            return f.others().stream().filter(o -> alike(o.symbol(), far, sure) >= 2).max(Comparator.comparingLong(o -> alike(o.symbol(), far, sure)))
                    .map(o -> new Found(o.symbol(), o.pose(), f.pixels(), f.u(), f.v(), o.good(), List.of(), List.of())).orElse(f);
        }).toList();
    }

    /** Some symbols nearly look the same once turned: then the one that stands upright, or is turned with the ring, is more likely. */
    private Found straightened(Found found) {
        Other own = new Other(found.symbol(), found.pose(), found.good());
        Other best = Stream.concat(Stream.of(own), found.turned().stream()).max(Comparator.comparingDouble(t -> t.good() - UPRIGHT * askew(found, t.pose()))).orElse(own);
        return best == own ? found : new Found(found.symbol(), best.pose(), found.pixels(), found.u(), found.v(), best.good(), found.others(), List.of());
    }

    /** Angle to the closest quarter turn, from upright or from the way to the middle of the ring. */
    private double askew(Found found, Pose pose) {
        double quarter = Math.PI / 2.0;
        double upright = Math.abs(Math.IEEEremainder(pose.angle(), quarter));
        double facing = Math.atan2(found.v() - this.centerV, found.u() - this.centerU);
        return fromCenter(found.u(), found.v()) <= 0.25 * this.radius ? upright : Math.min(upright, Math.abs(Math.IEEEremainder(pose.angle() - facing, quarter)));
    }

    private long alike(SymbolStrokes symbol, double far, List<Found> sure) {
        return sure.stream().filter(s -> s.symbol().id.equals(symbol.id) && Math.abs(fromCenter(s.u(), s.v()) - far) < 0.15 * this.radius).count();
    }

    // ------------------------------------------------------------------ pixels

    private double fromCenter(double u, double v) {
        return Math.hypot(u - this.centerU, v - this.centerV);
    }

    private double fromCenter(int pixel) {
        return fromCenter(pixel % this.width + 0.5, pixel / this.width + 0.5);
    }

    private double closest(int[] pixels) {
        return Arrays.stream(pixels).mapToDouble(this::fromCenter).min().orElseThrow();
    }

    private double farthest(int[] pixels) {
        return Arrays.stream(pixels).mapToDouble(this::fromCenter).max().orElseThrow();
    }

    /** {left, top, right, bottom} */
    private int[] box(int[] pixels) {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, 0, 0};
        for (int p : pixels) {
            box[0] = Math.min(box[0], p % this.width);
            box[1] = Math.min(box[1], p / this.width);
            box[2] = Math.max(box[2], p % this.width);
            box[3] = Math.max(box[3], p / this.width);
        }
        return box;
    }

    private int extent(int[] pixels) {
        int[] box = box(pixels);
        return Math.max(box[2] - box[0], box[3] - box[1]) + 1;
    }

    private double middleFromCenter(int[] pixels) {
        int[] box = box(pixels);
        return fromCenter((box[0] + box[2] + 1) / 2.0, (box[1] + box[3] + 1) / 2.0);
    }

    private static int[] concat(List<int[]> parts) {
        return parts.stream().flatMapToInt(Arrays::stream).toArray();
    }

    /** The same for the same pixels in any order. */
    private static long key(int[] pixels) {
        long key = 0;
        for (int pixel : pixels) {
            long z = pixel * 0x9E3779B97F4A7C15L + 0x9E3779B97F4A7C15L;
            z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
            z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
            key += z ^ z >>> 31;
        }
        return key;
    }

    /**
     * Ink that is in the same symbol for sure: its pixels are one pixel of length apart at most, from edge to edge. So one
     * empty pixel in a straight line, but not one between two corners, which is longer.
     */
    private List<int[]> parts(int[] pixels) {
        for (int pixel : pixels) {
            this.marked[pixel] = true;
        }
        int height = this.marked.length / this.width;
        List<int[]> parts = new ArrayList<>();
        for (int start : pixels) {
            if (!this.marked[start]) {
                continue;
            }
            this.marked[start] = false;
            int[] part = new int[pixels.length];
            int size = 1;
            part[0] = start;
            for (int i = 0; i < size; i++) {
                int u = part[i] % this.width;
                int v = part[i] / this.width;
                for (int dv = -2; dv <= 2; dv++) {
                    for (int du = -2; du <= 2; du++) {
                        if (Math.abs(du) + Math.abs(dv) < 4 && u + du >= 0 && u + du < this.width && v + dv >= 0 && v + dv < height && this.marked[(v + dv) * this.width + u + du]) {
                            this.marked[(v + dv) * this.width + u + du] = false;
                            part[size++] = (v + dv) * this.width + u + du;
                        }
                    }
                }
            }
            parts.add(Arrays.copyOf(part, size));
        }
        return parts;
    }

    /** Distance between two parts; anything above {@code limit} may be overestimated. */
    private double gap(int[] a, int[] b, double limit) {
        int[] s = box(a);
        int[] t = box(b);
        if (Math.max(Math.max(s[0] - t[2], t[0] - s[2]), Math.max(s[1] - t[3], t[1] - s[3])) > limit) {
            return Double.MAX_VALUE;
        }
        // On large drawings one pixel out of a few is enough
        int stepA = Math.max(1, a.length / 150);
        int stepB = Math.max(1, b.length / 150);
        long best = Long.MAX_VALUE;
        for (int i = 0; i < a.length; i += stepA) {
            for (int j = 0; j < b.length; j += stepB) {
                long du = a[i] % this.width - b[j] % this.width;
                long dv = a[i] / this.width - b[j] / this.width;
                best = Math.min(best, du * du + dv * dv);
            }
        }
        return Math.sqrt(best);
    }

    // ------------------------------------------------------------------ joining pieces

    /** What a group of ink is as a whole, or null. */
    private @Nullable Found whole(int[] pixels) {
        return this.known.computeIfAbsent(key(pixels), k -> {
            Found found = whole(pixels, this.width, SMALLEST * this.radius);
            return found == null ? List.of() : List.of(found);
        }).stream().findFirst().orElse(null);
    }

    /** @param smallest size of the smallest symbol that counts */
    static @Nullable Found whole(int[] pixels, int width, double smallest) {
        int minU = Arrays.stream(pixels).map(p -> p % width).min().orElse(0);
        int maxU = Arrays.stream(pixels).map(p -> p % width).max().orElse(0);
        int minV = Arrays.stream(pixels).map(p -> p / width).min().orElse(0);
        int maxV = Arrays.stream(pixels).map(p -> p / width).max().orElse(0);
        int size = Math.max(maxU - minU, maxV - minV) + 1;
        if (size < 4 || pixels.length < 5) {
            return null;
        }
        InkPage page = new InkPage(pixels, width, Math.max(1, size / 40));
        List<InkPage.Fit> fits = page.read();
        if (fits.isEmpty() || fits.getFirst().bad() >= WORST) {
            return null;
        }
        InkPage.Fit best = fits.getFirst();
        Pose pose = page.onDrawing(best.pose());
        if (SymbolStrokes.PIXELS_WIDE * pose.scale() < smallest) {
            return null;
        }
        Map<Boolean, List<Other>> close = fits.stream().skip(1).filter(f -> good(f) > good(best) - (f.symbol().id.equals(best.symbol().id) ? TURNED : DOUBT))
                .map(f -> new Other(f.symbol(), page.onDrawing(f.pose()), good(f))).collect(Collectors.partitioningBy(o -> o.symbol().id.equals(best.symbol().id)));
        return new Found(best.symbol(), pose, pixels, (minU + maxU + 1) / 2.0, (minV + maxV + 1) / 2.0, good(best), close.get(false), close.get(true));
    }

    static double good(InkPage.Fit fit) {
        return 1.0 - fit.bad() / WORST;
    }

    /** The ink of a symbol, weighted by how sure it is. */
    private static double worth(Found found, int[] pixels) {
        return (0.3 + found.good()) * pixels.length;
    }

    /** Some ink as one symbol, or as two around each other, if that explains it better than what is known. */
    private Group group(int[] pixels, double worth, List<Found> found, int read) {
        Found whole = whole(pixels);
        if (whole != null && worth(whole, pixels) >= worth) {
            worth = worth(whole, pixels);
            found = List.of(whole);
            read = pixels.length;
        }
        if (worth >= CLEAN * pixels.length && read >= pixels.length || middleFromCenter(pixels) >= 0.12 * this.radius) {
            return new Group(pixels, worth, found, read);
        }
        // A sign may go around the sigil: then the first pieces from the middle are one symbol, the others another.
        // By where each piece starts, then by where it ends: a sign in one piece may reach in between those of the sigil
        List<int[]> parts = parts(pixels);
        for (boolean last : new boolean[]{false, true}) {
            parts.sort(Comparator.comparingDouble(last ? this::farthest : this::closest));
            for (int k = 1; k < Math.min(parts.size(), 14); k++) {
                int[] inner = concat(parts.subList(0, k));
                int[] outer = concat(parts.subList(k, parts.size()));
                Found a = extent(outer) <= extent(inner) ? null : whole(inner);
                Found b = a == null ? null : whole(outer);
                if (b != null && worth(a, inner) + worth(b, outer) > worth) {
                    worth = worth(a, inner) + worth(b, outer);
                    found = List.of(a, b);
                    read = pixels.length;
                }
            }
        }
        return new Group(pixels, worth, found, read);
    }

    /** Joins the closest pieces first. At each step a group is one symbol if that explains it better than its parts. */
    private List<Group> split(List<int[]> parts) {
        TreeMap<Long, List<int[]>> pairs = new TreeMap<>();
        double limit = GAP * this.radius;
        for (int i = 0; i < parts.size(); i++) {
            for (int j = 0; j < i; j++) {
                double gap = gap(parts.get(i), parts.get(j), limit);
                if (gap <= limit) {
                    pairs.computeIfAbsent(Math.round(2.0 * gap), k -> new ArrayList<>()).add(new int[]{i, j});
                }
            }
        }
        Group[] groups = parts.stream().map(p -> group(p, 0.0, List.of(), 0)).toArray(Group[]::new);
        int[] of = IntStream.range(0, groups.length).toArray();
        // All that is equally close at once: a symbol often has several gaps alike
        for (List<int[]> close : pairs.values()) {
            int[] before = of.clone();
            for (int[] pair : close) {
                int from = of[pair[0]];
                int to = of[pair[1]];
                for (int i = 0; i < of.length && from != to; i++) {
                    of[i] = of[i] == from ? to : of[i];
                }
            }
            TreeMap<Integer, List<Integer>> into = new TreeMap<>();
            for (int i = 0; i < of.length; i++) {
                List<Integer> members = into.computeIfAbsent(of[i], k -> new ArrayList<>());
                if (!members.contains(before[i])) {
                    members.add(before[i]);
                }
            }
            into.forEach((to, from) -> {
                if (from.size() > 1) {
                    List<Group> joined = from.stream().map(f -> groups[f]).toList();
                    from.forEach(f -> groups[f] = null);
                    groups[to] = join(joined);
                }
            });
        }
        return new ArrayList<>(Arrays.stream(groups).filter(g -> g != null).toList());
    }

    private Group join(List<Group> groups) {
        int[] pixels = concat(groups.stream().map(Group::pixels).toList());
        double worth = groups.stream().mapToDouble(Group::worth).sum();
        List<Found> found = groups.stream().flatMap(g -> g.found().stream()).toList();
        int read = groups.stream().mapToInt(Group::read).sum();
        // Too large for one symbol: it stays as its parts
        return extent(pixels) > 1.5 * this.radius ? new Group(pixels, worth, found, read) : group(pixels, worth, found, read);
    }

    /**
     * A sign around the sigil, whose pieces each look like a symbol alone: the corners of Expansion are all Regions. Tries
     * the closest pieces to the middle, as many as it takes, when together they are centered on the ring.
     */
    private List<Group> around(List<Group> groups, List<int[]> all) {
        Found sigil = groups.stream().flatMap(g -> g.found().stream()).filter(f -> fromCenter(f.u(), f.v()) < 0.1 * this.radius)
                .min(Comparator.comparingDouble(f -> f.pose().scale())).orElse(null);
        if (sigil == null) {
            return groups;
        }
        double core = 1.3 * 0.55 * SymbolStrokes.PIXELS_WIDE * sigil.pose().scale();
        List<int[]> parts = all.stream().sorted(Comparator.comparingDouble(this::closest)).toList();
        int k = (int) parts.stream().filter(p -> farthest(p) < core).count();
        if (k == 0) {
            return groups;
        }
        Found sign = null;
        int end = 0;
        for (int m = k + 4; m <= Math.min(parts.size(), k + 20); m++) {
            int[] pixels = concat(parts.subList(k, m));
            Found found = middleFromCenter(pixels) > 0.08 * this.radius ? null : whole(pixels);
            if (found != null && found.good() > 0.5 && (sign == null || found.good() > sign.good())) {
                sign = found;
                end = m;
            }
        }
        Found inner = sign == null ? null : whole(concat(parts.subList(0, k)));
        if (inner == null) {
            return groups;
        }
        List<Group> other = new ArrayList<>();
        for (Found found : List.of(inner, sign)) {
            other.add(new Group(found.pixels(), worth(found, found.pixels()), List.of(found), found.pixels().length));
        }
        other.addAll(split(parts.subList(end, parts.size())));
        double before = groups.stream().mapToDouble(Group::worth).sum();
        double after = other.stream().mapToDouble(Group::worth).sum();
        // Fewer symbols that explain as much are more likely, unless all of them leave no doubt
        boolean simpler = count(other) + 3 <= count(groups) && after > 0.9 * before && before < CLEAN * groups.stream().mapToInt(g -> g.pixels().length).sum();
        return after > before || simpler ? other : groups;
    }

    private static int count(List<Group> groups) {
        return groups.stream().mapToInt(g -> g.found().size()).sum();
    }

    private List<Group> all(List<int[]> parts, int deep) {
        List<Group> groups = split(parts);
        if (deep == DEEP) {
            groups = around(groups, parts);
        }
        if (deep == 0) {
            return groups;
        }
        for (int i = 0; i < groups.size(); i++) {
            Group group = groups.get(i);
            if (group.worth() >= POOR * group.pixels().length) {
                continue;
            }
            long key = key(group.pixels()) * 31 + deep;
            List<Group> better = this.erased.get(key);
            if (better == null) {
                better = Stream.ofNullable(erase(group.pixels(), deep)).toList();
                this.erased.put(key, better);
            }
            if (!better.isEmpty() && better.getFirst().worth() > 1.05 * group.worth()) {
                groups.set(i, better.getFirst());
            }
        }
        return groups;
    }

    // ------------------------------------------------------------------ erasing what is known

    private record Try(double worth, SymbolStrokes symbol, Pose pose, double good) {
    }

    /** Looks for a symbol inside the ink, whatever else is there, erases it, and reads what is left. */
    private @Nullable Group erase(int[] pixels, int deep) {
        int size = extent(pixels);
        if (size < 8 || pixels.length < 12 || size > 2.2 * this.radius) {
            return null;
        }
        InkPage page = new InkPage(pixels, this.width, Math.max(1, size / 80));
        List<InkStrokes.Mark> strokes = InkStrokes.of(page).stream().limit(24).toList();
        boolean central = closest(pixels) < 0.25 * this.radius && middleFromCenter(pixels) < 0.5 * this.radius;
        double widest = Math.max(page.width, page.height);
        List<Try> tries = SymbolStrokes.ALL.parallelStream().flatMap(symbol -> inside(page, symbol, strokes, central, widest).stream())
                .sorted(Comparator.comparingDouble(Try::worth).reversed()).toList();
        Group best = null;
        List<SymbolStrokes> seen = new ArrayList<>();
        for (Try one : tries) {
            if (seen.contains(one.symbol())) {
                continue;
            }
            seen.add(one.symbol());
            if (seen.size() > 4) {
                break;
            }
            if (SymbolStrokes.PIXELS_WIDE * one.pose().scale() < Math.max(TINY_PIXELS, TINY * this.radius)) {
                continue;
            }
            Group group = without(pixels, one, deep - 1);
            if (group != null && group.read() >= ENOUGH * pixels.length && (best == null || group.worth() > best.worth())) {
                best = group;
            }
        }
        return best;
    }

    /** Where a symbol may be in some ink that also holds others. */
    private List<Try> inside(InkPage page, SymbolStrokes symbol, List<InkStrokes.Mark> strokes, boolean central, double widest) {
        List<Try> tries = new ArrayList<>();
        List<Pose> places = new ArrayList<>();
        strokes.forEach(mark -> InkStrokes.places(mark, symbol, places));
        if (central) {
            // Centered on the ring, in any size and at any angle
            for (int i = 0; i < 12; i++) {
                double scale = widest * 0.25 * Math.pow(1.14, i) / SymbolStrokes.PIXELS_WIDE;
                for (int turn = 0; turn < 36; turn++) {
                    double angle = 2.0 * Math.PI * turn / 36.0;
                    places.add(Pose.taking(symbol.middleX, symbol.middleY, page.fromDrawingU(this.centerU), page.fromDrawingV(this.centerV),
                            Math.cos(angle) * scale, Math.sin(angle) * scale));
                }
            }
        }
        record Place(Pose pose, double missing) {
        }
        places.stream().filter(p -> SymbolStrokes.PIXELS_WIDE * p.scale() >= 5.0 && SymbolStrokes.PIXELS_WIDE * p.scale() < 1.2 * widest)
                .map(p -> new Place(p, page.missing(symbol, p, 40, 0.4))).filter(p -> p.missing() < 0.4)
                // The larger of two that fit alike explains more
                .sorted(Comparator.comparingDouble(p -> p.missing() - 0.3 * p.pose().scale() * SymbolStrokes.PIXELS_WIDE / widest)).limit(3).forEach(p -> {
                    InkPage.Fit fit = page.settle(symbol, p.pose(), false);
                    if (fit.bad() >= LOOSE) {
                        return;
                    }
                    double explained = page.explained(symbol, fit.pose());
                    // Alone and nothing left over: only a forgotten stroke
                    boolean alone = explained >= LOOSE_ALONE * page.count;
                    if (fit.bad() > 0.75 * WORST && !alone || explained <= 0.1 * page.count) {
                        return;
                    }
                    double good = 1.0 - fit.bad() / LOOSE * (alone ? 0.6 : 1.0);
                    tries.add(new Try((0.3 + good) * explained, symbol, page.onDrawing(fit.pose()), good));
                });
        return tries;
    }

    /** The ink once a symbol is known to be there: that symbol, and what the rest is read as. */
    private @Nullable Group without(int[] pixels, Try found, int deep) {
        double limit = Math.max(InkPage.reach(found.pose()), 0.04 * SymbolStrokes.PIXELS_WIDE * found.pose().scale());
        List<int[]> own = new ArrayList<>();
        List<int[]> rest = new ArrayList<>();
        // All of a part or nothing: a symbol that takes half of one is not there
        for (int[] part : parts(pixels)) {
            double share = Arrays.stream(part).filter(p -> found.symbol().distance(found.pose(), p % this.width + 0.5, p / this.width + 0.5) <= limit).count() / (double) part.length;
            if (share > 0.15 && share < 0.85) {
                return null;
            }
            (share > 0.5 ? own : rest).add(part);
        }
        int[] ink = concat(own);
        if (contacts(ink, concat(rest), limit) > CONTACTS) {
            return null;
        }
        double[] middle = found.symbol().middle(found.pose());
        List<Found> all = new ArrayList<>(List.of(new Found(found.symbol(), found.pose(), ink, middle[0], middle[1], found.good(), List.of(), List.of())));
        double worth = (0.3 + found.good()) * ink.length;
        int read = ink.length;
        // Crumbs along the erased strokes are nothing
        rest.removeIf(p -> p.length <= 2);
        if (!rest.isEmpty()) {
            for (Group group : all(rest, deep)) {
                worth += group.worth();
                read += group.read();
                all.addAll(group.found());
            }
        }
        return new Group(pixels, worth, all, read);
    }

    /** Separate places where the rest touches a symbol. */
    private int contacts(int[] own, int[] rest, double limit) {
        for (int pixel : own) {
            this.marked[pixel] = true;
        }
        List<int[]> contacts = new ArrayList<>();
        int height = this.marked.length / this.width;
        for (int pixel : rest) {
            int u = pixel % this.width;
            int v = pixel / this.width;
            boolean touches = IntStream.range(0, 9).anyMatch(i -> {
                int nu = u + i % 3 - 1;
                int nv = v + i / 3 - 1;
                return nu >= 0 && nv >= 0 && nu < this.width && nv < height && this.marked[nv * this.width + nu];
            });
            if (touches && contacts.stream().allMatch(c -> Math.max(Math.abs(u - c[0]), Math.abs(v - c[1])) > 3.0 + limit)) {
                contacts.add(new int[]{u, v});
            }
        }
        for (int pixel : own) {
            this.marked[pixel] = false;
        }
        return contacts.size();
    }
}
