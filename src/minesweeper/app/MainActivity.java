package minesweeper.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

public class MainActivity extends Activity {
    private Board board;
    private BoardView view;
    private TextView scoreText, timeText, status, best;
    private Button face, mode;
    private boolean flagMode;
    private long startedAt;  // > 0 while the clock runs
    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable tickRun = new Runnable() { public void run() {
        showTime();
        tick.postDelayed(this, 250);
    }};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float dp = getResources().getDisplayMetrics().density;
        int pad = (int) (16 * dp);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        scoreText = counter();
        timeText = counter();
        timeText.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        face = new Button(this);
        face.setTextSize(26);
        face.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { newGame(); }});
        bar.addView(scoreText, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(face, new LinearLayout.LayoutParams(-2, -2));
        bar.addView(timeText, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        view = new BoardView(this);
        view.setListener(new BoardView.Listener() { public void onMove() { update(); }});
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, 0, 1);
        vp.topMargin = pad / 2;
        vp.bottomMargin = pad / 2;
        root.addView(view, vp);

        LinearLayout row = new LinearLayout(this);
        mode = new Button(this);
        mode.setTextSize(18);
        mode.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            flagMode = !flagMode;
            view.setFlagMode(flagMode);
            showMode();
            update();
        }});
        Button home = new Button(this);
        home.setText("⌖ Start");
        home.setTextSize(18);
        home.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { view.goHome(); }});
        row.addView(mode, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(home, new LinearLayout.LayoutParams(-2, -2));
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));

        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setTextSize(16);
        status.setPadding(0, pad / 2, 0, 0);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        best = new TextView(this);
        best.setGravity(Gravity.CENTER);
        best.setAlpha(0.7f);
        root.addView(best, new LinearLayout.LayoutParams(-1, -2));

        // targetSdk 35+ forces edge-to-edge: wrap so system bars don't cover the UI
        LinearLayout outer = new LinearLayout(this);
        outer.setFitsSystemWindows(true);
        outer.addView(root, new LinearLayout.LayoutParams(-1, -1));
        setContentView(outer);

        showMode();
        board = loadGame();
        if (board == null) board = new Board();
        view.setBoard(board);
        update();
    }

    private TextView counter() {
        TextView t = new TextView(this);
        t.setTextSize(22);
        t.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        return t;
    }

    private void newGame() {
        stopClock();
        board = new Board();
        view.setBoard(board);
        update();
    }

    private void showMode() {
        mode.setText(flagMode ? "🚩 Flag mode" : "⛏ Dig mode");
    }

    private void update() {
        if (board.state == Board.PLAYING && startedAt == 0) startClock();
        if (board.over()) stopClock();
        scoreText.setText("✓ " + board.opened);
        showTime();
        SharedPreferences p = getSharedPreferences("scores", MODE_PRIVATE);
        int bestCells = p.getInt("bestCells", 0);
        if (board.opened > bestCells) {
            bestCells = board.opened;
            p.edit().putInt("bestCells", bestCells).apply();
        }
        String flags = "🚩 " + board.flags() + " placed";
        switch (board.state) {
            case Board.READY:
                face.setText("🙂");
                status.setText("Endless board, " + Math.round(Board.DENSITY * 100)
                        + "% mines. Tap any square to start; drag to explore.");
                break;
            case Board.PLAYING:
                face.setText("🙂");
                status.setText(flags + " · tap = " + (flagMode ? "flag" : "dig")
                        + ", long-press = " + (flagMode ? "dig" : "flag"));
                break;
            case Board.LOST:
                face.setText("😵");
                status.setText("Boom! You cleared " + board.opened + " cells. Tap the face to play again.");
                break;
        }
        best.setText(bestCells > 0 ? "Best: " + bestCells + " cells" : "");
    }

    private long now() { return board.elapsedMs + (startedAt > 0 ? SystemClock.elapsedRealtime() - startedAt : 0); }

    private void showTime() {
        long t = now() / 1000;
        timeText.setText(t < 3600 ? String.format("%d:%02d", t / 60, t % 60)
                : String.format("%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60));
    }

    private void startClock() {
        startedAt = SystemClock.elapsedRealtime();
        tick.removeCallbacks(tickRun);
        tick.post(tickRun);
    }

    private void stopClock() {
        board.elapsedMs = now();
        startedAt = 0;
        tick.removeCallbacks(tickRun);
    }

    @Override protected void onPause() {
        super.onPause();
        if (startedAt > 0) stopClock();
        saveGame();
    }

    @Override protected void onResume() {
        super.onResume();
        if (board != null && board.state == Board.PLAYING && startedAt == 0) startClock();
    }

    // ---- the current game is kept in a file so a long run survives the app being closed ----

    private File saveFile() { return new File(getFilesDir(), "game.bin"); }

    private void saveGame() {
        File tmp = new File(getFilesDir(), "game.tmp");
        try {
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)));
            try { board.save(out); } finally { out.close(); }
            tmp.renameTo(saveFile());
        } catch (Exception e) {
            tmp.delete();
        }
    }

    private Board loadGame() {
        File f = saveFile();
        if (!f.exists()) return null;
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)));
            try { return Board.load(in); } finally { in.close(); }
        } catch (Exception e) {
            return null;
        }
    }
}
