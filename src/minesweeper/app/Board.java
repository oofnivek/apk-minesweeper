package minesweeper.app;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;

/**
 * Rules for an endless Minesweeper board. A cell's mine comes from a hash of (seed, x, y), so
 * any cell can be computed when needed; only opened and flagged cells are stored.
 */
public class Board {
    public static final int READY = 0, PLAYING = 1, LOST = 3;
    public static final double DENSITY = 0.15;
    /** Upper bound for one flood fill; an open 0 at the edge can be tapped to continue. */
    static final int FLOOD_CAP = 50000;

    public long seed;
    public int state = READY;
    public int startX, startY;           // first tap; it and its neighbours never hold a mine
    public int boomX, boomY;             // the mine that ended the game
    public int opened;                   // score: number of cells cleared
    public long elapsedMs;               // play time, kept by MainActivity
    public float camX = -3.5f, camY = -4.5f;  // top-left of the view, in cells (kept by BoardView)
    private final HashSet<Long> open = new HashSet<Long>();
    private final HashSet<Long> flag = new HashSet<Long>();

    public Board() { seed = new Random().nextLong(); }

    static long key(int x, int y) { return ((long) x << 32) | (y & 0xFFFFFFFFL); }

    private static long mix(long z) {  // SplitMix64 finaliser
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public boolean isMine(int x, int y) {
        if (state == READY) return false;
        if (Math.abs(x - startX) <= 1 && Math.abs(y - startY) <= 1) return false;
        return (mix(seed ^ mix(key(x, y))) >>> 11) * 0x1.0p-53 < DENSITY;
    }

    public int adj(int x, int y) {
        int n = 0;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++)
                if ((dx != 0 || dy != 0) && isMine(x + dx, y + dy)) n++;
        return n;
    }

    public boolean isOpen(int x, int y) { return open.contains(key(x, y)); }
    public boolean isFlag(int x, int y) { return flag.contains(key(x, y)); }
    public int flags() { return flag.size(); }
    public boolean over() { return state == LOST; }

    /** Opens a cell; tapping an open cell opens its neighbours when its flags match its number. */
    public boolean reveal(int x, int y) {
        if (over() || isFlag(x, y)) return false;
        if (state == READY) { startX = x; startY = y; state = PLAYING; }
        if (isOpen(x, y)) return chord(x, y);
        return openCell(x, y);
    }

    private boolean openCell(int x, int y) {
        if (isMine(x, y)) { lose(x, y); return true; }
        if (open.add(key(x, y))) opened++;
        flood(x, y);
        return true;
    }

    private void flood(int x0, int y0) {
        ArrayDeque<long[]> q = new ArrayDeque<long[]>();
        q.add(new long[]{x0, y0});
        int budget = FLOOD_CAP;
        while (!q.isEmpty() && budget-- > 0) {
            long[] c = q.poll();
            int x = (int) c[0], y = (int) c[1];
            if (adj(x, y) != 0) continue;
            for (int dy = -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, ny = y + dy;
                    long k = key(nx, ny);
                    if (open.contains(k) || flag.contains(k) || isMine(nx, ny)) continue;
                    open.add(k);
                    opened++;
                    q.add(new long[]{nx, ny});
                }
        }
    }

    private boolean chord(int x, int y) {
        int n = adj(x, y);
        if (n == 0) {  // only matters if a flood fill stopped at its cap
            int before = opened;
            flood(x, y);
            return opened != before;
        }
        int f = 0;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++)
                if (isFlag(x + dx, y + dy)) f++;
        if (f != n) return false;
        boolean changed = false;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (isOpen(nx, ny) || isFlag(nx, ny)) continue;
                changed = true;
                openCell(nx, ny);
                if (over()) return true;
            }
        return changed;
    }

    public boolean toggleFlag(int x, int y) {
        if (over() || isOpen(x, y)) return false;
        long k = key(x, y);
        if (!flag.remove(k)) flag.add(k);
        return true;
    }

    private void lose(int x, int y) {
        boomX = x;
        boomY = y;
        state = LOST;
    }

    // ---- saving ----

    private static final int VERSION = 1;

    public void save(DataOutputStream out) throws IOException {
        out.writeInt(VERSION);
        out.writeLong(seed);
        out.writeInt(state);
        out.writeInt(startX); out.writeInt(startY);
        out.writeInt(boomX); out.writeInt(boomY);
        out.writeInt(opened);
        out.writeLong(elapsedMs);
        out.writeFloat(camX); out.writeFloat(camY);
        out.writeInt(open.size());
        for (Long k : open) out.writeLong(k);
        out.writeInt(flag.size());
        for (Long k : flag) out.writeLong(k);
    }

    public static Board load(DataInputStream in) throws IOException {
        if (in.readInt() != VERSION) throw new IOException("old save");
        Board b = new Board();
        b.seed = in.readLong();
        b.state = in.readInt();
        b.startX = in.readInt(); b.startY = in.readInt();
        b.boomX = in.readInt(); b.boomY = in.readInt();
        b.opened = in.readInt();
        b.elapsedMs = in.readLong();
        b.camX = in.readFloat(); b.camY = in.readFloat();
        for (int n = in.readInt(); n > 0; n--) b.open.add(in.readLong());
        for (int n = in.readInt(); n > 0; n--) b.flag.add(in.readLong());
        return b;
    }
}
