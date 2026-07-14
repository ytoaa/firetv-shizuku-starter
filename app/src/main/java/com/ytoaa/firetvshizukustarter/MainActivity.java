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
    // Diagnostic-only address verified for the current AFTKA test device.
    private static final String TAILSCALE_DEVICE = "100.64.1.95";
    // Diagnostic-only Mac LAN relay address/port. The relay forwards bytes unchanged to the device.
    // Fire TV can reach this address directly; inbound traffic to the Mac Tailscale IP times out.
    static final String MAC_RELAY = "192.168.0.111";
    static final int MAC_RELAY_PORT = 37655;
    private static final int PORT = 5555;
    private static final int TIMEOUT_MS = 1500;
    private static final int ADB_PROTOCOL_VERSION = 0x01000001;
    private static final int ADB_MAX_PAYLOAD = 1024 * 1024;
    // AOSP host feature banner observed from the working platform-tools host.
    // push_sync is appended by the host-features path in adb.cpp.
    private static final String HOST_FEATURE_BANNER =
            "host::features=shell_v2,cmd,stat_v2,ls_v2,fixed_push_mkdir,apex,abb,"
                    + "fixed_push_symlink_timestamp,abb_exec,remount_shell,track_app,"
                    + "sendrecv_v2,sendrecv_v2_brotli,sendrecv_v2_lz4,sendrecv_v2_zstd,"
                    + "sendrecv_v2_dry_run_send,openscreen_mdns,devicetracker_proto_format,"
                    + "devraw,app_info,server_status,push_sync;";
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
        Button compare = findViewById(R.id.compare_button);
        compare.setOnClickListener(this::runEndpointComparison);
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

    private void runEndpointComparison(View ignored) {
        result.setText(R.string.comparing_endpoints);
        setButtonsEnabled(false);
        executor.execute(() -> {
            EndpointDiagnosticResult loopback = probeEndpoint(
                    "LOOPBACK 127.0.0.1:5555", LOOPBACK, PORT);
            EndpointDiagnosticResult tailscale = probeEndpoint(
                    "TAILSCALE DEVICE 100.64.1.95:5555", TAILSCALE_DEVICE, PORT);
            EndpointDiagnosticResult relay = probeEndpoint(
                    relayLabel(), MAC_RELAY, MAC_RELAY_PORT);
            showComparisonResult(loopback, tailscale, relay);
        });
    }

    static String relayLabel() {
        return "MAC RELAY 192.168.0.111:37655";
    }

    private EndpointDiagnosticResult probeEndpoint(String label, String host, int port) {
        boolean connected = false;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            connected = true;
            socket.setSoTimeout(TIMEOUT_MS);
            OutputStream output = socket.getOutputStream();
            output.write(buildConnectionPacket());
            output.flush();
            AdbHandshakeResult.Status status = AdbHandshakeResult.classifyResponse(
                    readHeader(socket.getInputStream()));
            return new EndpointDiagnosticResult(label, ProbeResult.Status.CONNECTED, status, null);
        } catch (Exception exception) {
            ProbeResult.Status tcp = connected ? ProbeResult.Status.CONNECTED
                    : ProbeResult.classify(exception);
            AdbHandshakeResult.Status adb = connected
                    ? AdbHandshakeResult.classifyException(exception) : null;
            return new EndpointDiagnosticResult(label, tcp, adb, exception);
        }
    }

    static byte[] buildConnectionPayload() {
        return HOST_FEATURE_BANNER.getBytes(StandardCharsets.US_ASCII);
    }

    static byte[] buildConnectionPacket() {
        byte[] payload = buildConnectionPayload();
        byte[] packet = new byte[24 + payload.length];
        putInt(packet, 0, 0x4e584e43); // CNXN
        putInt(packet, 4, ADB_PROTOCOL_VERSION); // Android 9 A_VERSION
        putInt(packet, 8, ADB_MAX_PAYLOAD); // standard host maximum payload
        putInt(packet, 12, payload.length);
        // Android 9's A_VERSION_SKIP_CHECKSUM disables the legacy payload checksum.
        putInt(packet, 16, 0);
        putInt(packet, 20, 0x4e584e43 ^ 0xffffffff); // ADB command magic
        System.arraycopy(payload, 0, packet, 24, payload.length);
        return packet;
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

    private void showComparisonResult(EndpointDiagnosticResult loopback,
            EndpointDiagnosticResult tailscale, EndpointDiagnosticResult relay) {
        runOnUiThread(() -> {
            result.setText(loopback.format() + "\n\n" + tailscale.format()
                    + "\n\n" + relay.format());
            setButtonsEnabled(true);
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        findViewById(R.id.probe_button).setEnabled(enabled);
        findViewById(R.id.handshake_button).setEnabled(enabled);
        findViewById(R.id.compare_button).setEnabled(enabled);
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
