package dev.ayazmirza.gdl;

import android.app.Activity;
import android.content.Intent;
import android.media.MediaScannerConnection;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import com.chaquo.python.Python;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final Pattern URL = Pattern.compile("https?://\\S+");
    // gallery-dl keeps global state, so only one job per process
    private static volatile boolean running;

    private EditText input;
    private Button go;
    private TextView logView;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        input = findViewById(R.id.input);
        go = findViewById(R.id.go);
        logView = findViewById(R.id.log);
        scroll = findViewById(R.id.scroll);

        go.setOnClickListener(v -> start(input.getText().toString()));
        input.setOnEditorActionListener((v, action, e) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            start(input.getText().toString());
            return true;
        });
        handleShare(getIntent());
    }

    private void handleShare(Intent intent) {
        if (!Intent.ACTION_SEND.equals(intent.getAction())) return;
        String text = intent.getStringExtra(Intent.EXTRA_TEXT);
        Matcher m = URL.matcher(text == null ? "" : text);
        if (!m.find()) {
            write("No link found in shared text.\n");
            return;
        }
        input.setText(m.group());
        start(m.group());
    }

    private void start(String line) {
        // shortcut: whitespace split, so options can't contain quoted spaces; use config.json for those
        String[] parts = line.trim().split("\\s+");
        if (parts[0].isEmpty()) return;
        if (running) {
            write("Busy: wait for the current download to finish.\n");
            return;
        }
        running = true;
        go.setEnabled(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        File out = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "gallery-dl");
        out.mkdirs();
        List<String> args = new ArrayList<>(Arrays.asList("-d", out.getPath()));
        File conf = new File(out, "config.json"); // optional: cookies, logins, filename formats
        if (conf.isFile()) args.addAll(Arrays.asList("-c", conf.getPath()));
        args.addAll(Arrays.asList(parts));
        write("$ gallery-dl " + String.join(" ", args) + "\n");

        // shortcut: runs on a plain thread, so Android may kill a long job once the app is backgrounded; move to a foreground service if that bites
        new Thread(() -> {
            Set<String> before = listFiles(out, new HashSet<>());
            int code;
            try {
                code = Python.getInstance().getModule("runner")
                        .callAttr("run", args.toArray(new String[0]), this).toInt();
            } catch (Throwable e) {
                write(e + "\n");
                code = -1;
            }
            // diff instead of mtime: gallery-dl sets file mtime from the server
            Set<String> added = listFiles(out, new HashSet<>());
            added.removeAll(before);
            if (!added.isEmpty()) MediaScannerConnection.scanFile(this, added.toArray(new String[0]), null, null);

            int exit = code;
            runOnUiThread(() -> {
                write((exit == 0 ? "Done" : "Finished with exit code " + exit) + ": "
                        + added.size() + " new file(s) in " + out + "\n\n");
                running = false;
                go.setEnabled(true);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }).start();
    }

    private static Set<String> listFiles(File dir, Set<String> acc) {
        File[] files = dir.listFiles();
        if (files == null) return acc;
        for (File f : files) {
            if (f.isDirectory()) listFiles(f, acc);
            else acc.add(f.getPath());
        }
        return acc;
    }

    /** Called from Python (runner.py) on a background thread with gallery-dl's output. */
    public void write(String s) {
        runOnUiThread(() -> {
            logView.append(s);
            scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        });
    }
}
