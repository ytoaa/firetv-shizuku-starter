package com.ytoaa.firetvshizukustarter;

import static org.junit.Assert.assertEquals;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.junit.Test;

public class ProbeResultTest {
    @Test public void classifiesTimeout() {
        assertEquals(ProbeResult.Status.TIMEOUT, ProbeResult.classify(new SocketTimeoutException("timed out")));
    }

    @Test public void classifiesRefused() {
        assertEquals(ProbeResult.Status.REFUSED, ProbeResult.classify(new ConnectException("Connection refused")));
    }

    @Test public void formatsClassAndMessage() {
        assertEquals("ERROR\nIllegalStateException: broken", ProbeResult.format(
                ProbeResult.Status.ERROR, new IllegalStateException("broken")));
    }

    @Test public void classifiesAdbResponseCommands() {
        assertEquals(AdbHandshakeResult.Status.CNXN,
                AdbHandshakeResult.classifyResponse(header(0x4e584e43)));
        assertEquals(AdbHandshakeResult.Status.AUTH,
                AdbHandshakeResult.classifyResponse(header(0x48545541)));
        assertEquals(AdbHandshakeResult.Status.FAIL,
                AdbHandshakeResult.classifyResponse(header(0x4c494146)));
    }

    @Test public void classifiesIncompleteResponseAsEof() {
        assertEquals(AdbHandshakeResult.Status.EOF,
                AdbHandshakeResult.classifyResponse(new byte[0]));
        assertEquals(AdbHandshakeResult.Status.EOF,
                AdbHandshakeResult.classifyResponse(new byte[23]));
    }

    @Test public void classifiesUnknownCommandAsError() {
        assertEquals(AdbHandshakeResult.Status.ERROR,
                AdbHandshakeResult.classifyResponse(header(0x12345678)));
    }

    @Test public void classifiesSocketTimeout() {
        assertEquals(AdbHandshakeResult.Status.TIMEOUT,
                AdbHandshakeResult.classifyException(new SocketTimeoutException("timed out")));
    }

    @Test public void connectionPacketUsesAndroid9AdbProtocolVersion() {
        byte[] packet = MainActivity.buildConnectionPacket();
        assertEquals(0x01000001,
                ByteBuffer.wrap(packet, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt());
    }

    @Test public void formatsEndpointWithTcpAndAdbOutcome() {
        assertEquals("LOOPBACK 127.0.0.1:5555\nTCP: CONNECTED\nADB: EOF",
                new EndpointDiagnosticResult("LOOPBACK 127.0.0.1:5555",
                        ProbeResult.Status.CONNECTED, AdbHandshakeResult.Status.EOF, null).format());
    }

    @Test public void formatsEndpointConnectFailureWithoutAdbOutcome() {
        assertEquals("TAILSCALE DEVICE 100.64.1.95:5555\nTCP: REFUSED\nConnectException: refused",
                new EndpointDiagnosticResult("TAILSCALE DEVICE 100.64.1.95:5555",
                        ProbeResult.Status.REFUSED, null,
                        new java.net.ConnectException("refused")).format());
    }

    @Test public void connectionPacketDisablesLegacyChecksumForAndroid9Protocol() {
        byte[] packet = MainActivity.buildConnectionPacket();
        assertEquals(0,
                ByteBuffer.wrap(packet, 16, 4).order(ByteOrder.LITTLE_ENDIAN).getInt());
    }

    private static byte[] header(int command) {
        byte[] header = new byte[24];
        ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).putInt(command);
        return header;
    }
}
