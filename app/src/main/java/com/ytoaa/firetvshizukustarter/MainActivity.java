package com.ytoaa.firetvshizukustarter;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView result;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        result = findViewById(R.id.probe_result);
        Button probe = findViewById(R.id.probe_button);
        probe.setOnClickListener(this::runProbe);
        probe.requestFocus();
    }

    private void runProbe(View ignored) {
        result.setText(R.string.probing);
        findViewById(R.id.probe_button).setEnabled(false);
        executor.execute(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("127.0.0.1", 5555), 1500);
                showResult(ProbeResult.Status.CONNECTED, null);
            } catch (Exception exception) {
                showResult(ProbeResult.classify(exception), exception);
            }
        });
    }

    private void showResult(ProbeResult.Status status, Exception exception) {
        runOnUiThread(() -> {
            result.setText(ProbeResult.format(status, exception));
            findViewById(R.id.probe_button).setEnabled(true);
        });
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
