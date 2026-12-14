package minesweeper.app;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.OverScroller;

/** Shows an 8×10 window onto the endless board. Drag or fling to pan; tap / long-press to play. */
public class BoardView extends View {
    public interface Listener { void onMove(); }

    public static final int COLS = 8, ROWS = 10;  // cells shown across and down

    private Board board;
    private Listener listener;
    private boolean flagMode, tapStopsFling;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final GestureDetector gestures;
    private final OverScroller scroller;
    private final float dp;

    // light / dark palettes
    private int bg, closed, closedHi, closedLo, opened, boom, startMark;
    private int[] numColor;

    public BoardView(Context ctx) {
        super(ctx);
        dp = getResources().getDisplayMetrics().density;
        scroller = new OverScroller(ctx);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        setPalette();
        gestures = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                tapStopsFling = !scroller.isFinished();
                scroller.forceFinished(true);
                return true;
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                float s = cell();
                board.camX += dx / s;
                board.camY += dy / s;
                invalidate();
                return true;
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                float s = cell();
                int big = Integer.MAX_VALUE / 2;
                scroller.fling(Math.round(board.camX * s), Math.round(board.camY * s),
                        Math.round(-vx), Math.round(-vy), -big, big, -big, big);
                postInvalidateOnAnimation();
                return true;
            }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                if (tapStopsFling) return true;  // that tap only stopped the board moving
                int x = cellX(e.getX()), y = cellY(e.getY());
                // a tap on an open number always chords, even in flag mode
                if (flagMode && !board.isOpen(x, y)) flag(x, y); else act(board.reveal(x, y));
                return true;
            }
            @Override public void onLongPress(MotionEvent e) {
                if (tapStopsFling) return;
                int x = cellX(e.getX()), y = cellY(e.getY());
                if (flagMode) act(board.reveal(x, y)); else flag(x, y);
            }
        });
    }

    private void setPalette() {
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (night) {
            bg = 0xFF121212; closed = 0xFF4A5A6A; closedHi = 0xFF6B7D8F; closedLo = 0xFF2F3B46;
            opened = 0xFF2C2C2C; boom = 0xFFC62828;
            startMark = 0x3366BB6A;
            numColor = new int[]{0, 0xFF64B5F6, 0xFF81C784, 0xFFE57373, 0xFFBA68C8,
                    0xFFFFB74D, 0xFF4DD0E1, 0xFFEEEEEE, 0xFFBDBDBD};
        } else {
            bg = 0xFFE0E0E0; closed = 0xFF90A4AE; closedHi = 0xFFC5D0D6; closedLo = 0xFF546E7A;
            opened = 0xFFFAFAFA; boom = 0xFFE53935;
            startMark = 0x332E7D32;
            numColor = new int[]{0, 0xFF1565C0, 0xFF2E7D32, 0xFFC62828, 0xFF283593,
                    0xFF6D1B1B, 0xFF00838F, 0xFF212121, 0xFF757575};
        }
    }

    @Override protected void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        setPalette();
        invalidate();
    }

    public void setBoard(Board b) { board = b; scroller.forceFinished(true); invalidate(); }
    public void setListener(Listener l) { listener = l; }
    public void setFlagMode(boolean on) { flagMode = on; }

    /** Smoothly scrolls so the first tapped cell is in the middle. */
    public void goHome() {
        float s = cell();
        float tx = board.startX + 0.5f - COLS / 2f, ty = board.startY + 0.5f - ROWS / 2f;
        int sx = Math.round(board.camX * s), sy = Math.round(board.camY * s);
        scroller.forceFinished(true);
        scroller.startScroll(sx, sy, Math.round(tx * s) - sx, Math.round(ty * s) - sy, 400);
        postInvalidateOnAnimation();
    }

    @Override public void computeScroll() {
        if (board != null && scroller.computeScrollOffset()) {
            float s = cell();
            board.camX = scroller.getCurrX() / s;
            board.camY = scroller.getCurrY() / s;
            postInvalidateOnAnimation();
        }
    }

    private void flag(int x, int y) {
        if (board.toggleFlag(x, y)) {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            act(true);
        }
    }

    private void act(boolean changed) {
        if (!changed) return;
        invalidate();
        if (listener != null) listener.onMove();
    }

    private float cell() { return Math.max(1f, (float) getWidth() / COLS); }
    private int cellX(float px) { return (int) Math.floor(board.camX + px / cell()); }
    private int cellY(float py) { return (int) Math.floor(board.camY + py / cell()); }

    @Override public boolean onTouchEvent(MotionEvent e) { return gestures.onTouchEvent(e) || super.onTouchEvent(e); }

    @Override protected void onMeasure(int w, int h) {
        // square cells: as wide as the screen allows, shrunk if 10 rows don't fit the height
        int sw = MeasureSpec.getSize(w), sh = MeasureSpec.getSize(h);
        int s = sw / COLS;
        if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) s = Math.min(s, sh / ROWS);
        setMeasuredDimension(s * COLS, s * ROWS);
    }

    @Override protected void onDraw(Canvas cv) {
        if (board == null) return;
        cv.drawColor(bg);
        float s = cell(), gap = Math.max(1, 1.5f * dp), rad = 4 * dp;
        text.setTextSize(s * 0.6f);
        float textDy = -(text.descent() + text.ascent()) / 2;
        boolean lost = board.over();
        int x0 = (int) Math.floor(board.camX), y0 = (int) Math.floor(board.camY);
        for (int y = y0; y <= y0 + ROWS; y++) {
            for (int x = x0; x <= x0 + COLS; x++) {
                float px = (x - board.camX) * s, py = (y - board.camY) * s;
                boolean open = board.isOpen(x, y), flagged = board.isFlag(x, y);
                boolean mine = (open || lost) && board.isMine(x, y);
                boolean exploded = lost && x == board.boomX && y == board.boomY;
                boolean showOpen = open || exploded || (lost && mine && !flagged);
                rect.set(px + gap, py + gap, px + s - gap, py + s - gap);
                if (showOpen) {
                    fill.setColor(exploded ? boom : opened);
                    cv.drawRoundRect(rect, rad, rad, fill);
                    if (board.state != Board.READY && x == board.startX && y == board.startY) {
                        fill.setColor(startMark);  // tint the starting cell so it can be found again
                        cv.drawRoundRect(rect, rad, rad, fill);
                    }
                } else {
                    // raised square tile: dark bottom-right edge, light top-left edge, flat face
                    float bev = Math.max(2, 2.5f * dp);
                    fill.setColor(closedLo);
                    cv.drawRoundRect(rect, rad, rad, fill);
                    fill.setColor(closedHi);
                    rect.set(px + gap, py + gap, px + s - gap - bev, py + s - gap - bev);
                    cv.drawRoundRect(rect, rad, rad, fill);
                    fill.setColor(closed);
                    rect.set(px + gap + bev, py + gap + bev, px + s - gap - bev, py + s - gap - bev);
                    cv.drawRoundRect(rect, rad * 0.6f, rad * 0.6f, fill);
                }
                float cx = px + s / 2, cy = py + s / 2 + textDy;
                if (flagged) {
                    text.setColor(0xFF000000);
                    cv.drawText("🚩", cx, cy, text);
                    if (lost && !mine) { text.setColor(0xFFD50000); cv.drawText("✕", cx, cy, text); }
                } else if (mine && showOpen) {
                    text.setColor(0xFF000000);
                    cv.drawText("💣", cx, cy, text);
                } else if (open) {
                    int n = board.adj(x, y);
                    if (n > 0) {
                        text.setColor(numColor[n]);
                        cv.drawText(String.valueOf(n), cx, cy, text);
                    }
                }
            }
        }
    }
}
