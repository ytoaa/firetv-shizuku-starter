package com.ytoaa.firetvshizukustarter;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String LOOPBACK = "127.0.0.1";
    private static final int PORT = 5555;
    private static final int TIMEOUT_MS = 1500;
    private static final int ADB_PROTOCOL_VERSION = 0x01000001;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView result;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        result = findViewById(R.id.probe_result);
        Button probe = findViewById(R.id.probe_button);
        probe.setOnClickListener(this::runProbe);
        Button handshake = findViewById(R.id.handshake_button);
        handshake.setOnClickListener(this::runHandshake);
        probe.requestFocus();
    }

    private void runProbe(View ignored) {
        result.setText(R.string.probing);
        setButtonsEnabled(false);
        executor.execute(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(LOOPBACK, PORT), TIMEOUT_MS);
                showResult(ProbeResult.Status.CONNECTED, null);
            } catch (Exception exception) {
                showResult(ProbeResult.classify(exception), exception);
            }
        });
    }

    private void runHandshake(View ignored) {
        result.setText(R.string.handshaking);
        setButtonsEnabled(false);
        executor.execute(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(LOOPBACK, PORT), TIMEOUT_MS);
                socket.setSoTimeout(TIMEOUT_MS);
                OutputStream output = socket.getOutputStream();
                output.write(buildConnectionPacket());
                output.flush();
                byte[] header = readHeader(socket.getInputStream());
                showHandshakeResult(AdbHandshakeResult.classifyResponse(header), null);
            } catch (Exception exception) {
                showHandshakeResult(AdbHandshakeResult.classifyException(exception), exception);
            }
        });
    }

    static byte[] buildConnectionPacket() {
        byte[] payload = "host::features=shell_v2,cmd,stat_v2;".getBytes(StandardCharsets.US_ASCII);
        byte[] packet = new byte[24 + payload.length];
        putInt(packet, 0, 0x4e584e43); // CNXN
        putInt(packet, 4, ADB_PROTOCOL_VERSION); // Android 9 A_VERSION
        putInt(packet, 8, 4096); // max payload accepted by this diagnostic
        putInt(packet, 12, payload.length);
        putInt(packet, 16, checksum(payload));
        putInt(packet, 20, 0x4e584e43 ^ 0xffffffff); // ADB command magic
        System.arraycopy(payload, 0, packet, 24, payload.length);
        return packet;
    }

    private static int checksum(byte[] payload) {
        int sum = 0;
        for (byte value : payload) sum += value & 0xff;
        return sum;
    }

    private static void putInt(byte[] target, int offset, int value) {
        target[offset] = (byte) value;
        target[offset + 1] = (byte) (value >>> 8);
        target[offset + 2] = (byte) (value >>> 16);
        target[offset + 3] = (byte) (value >>> 24);
    }

    private static byte[] readHeader(InputStream input) throws IOException {
        byte[] header = new byte[24];
        int offset = 0;
        while (offset < header.length) {
            int count = input.read(header, offset, header.length - offset);
            if (count < 0) throw new EOFException("ADB peer closed before 24-byte header");
            offset += count;
        }
        return header;
    }

    private void showResult(ProbeResult.Status status, Exception exception) {
        runOnUiThread(() -> {
            result.setText(ProbeResult.format(status, exception));
            setButtonsEnabled(true);
        });
    }

    private void showHandshakeResult(AdbHandshakeResult.Status status, Exception exception) {
        runOnUiThread(() -> {
            result.setText(AdbHandshakeResult.format(status, exception));
            setButtonsEnabled(true);
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        findViewById(R.id.probe_button).setEnabled(enabled);
        findViewById(R.id.handshake_button).setEnabled(enabled);
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
