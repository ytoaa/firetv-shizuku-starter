package com.ytoaa.firetvshizukustarter;

import java.net.SocketTimeoutException;

/** Pure classification for the first ADB protocol response. No authentication is performed. */
public final class AdbHandshakeResult {
    public enum Status { CNXN, AUTH, FAIL, EOF, TIMEOUT, ERROR }

    private static final int CNXN = 0x4e584e43;
    private static final int AUTH = 0x48545541;
    private static final int FAIL = 0x4c494146;

    private AdbHandshakeResult() { }

    public static Status classifyResponse(byte[] header) {
        if (header == null || header.length < 24) return Status.EOF;
        int command = (header[0] & 0xff)
                | ((header[1] & 0xff) << 8)
                | ((header[2] & 0xff) << 16)
                | ((header[3] & 0xff) << 24);
        if (command == CNXN) return Status.CNXN;
        if (command == AUTH) return Status.AUTH;
        if (command == FAIL) return Status.FAIL;
        return Status.ERROR;
    }

    public static Status classifyException(Exception exception) {
        if (exception instanceof SocketTimeoutException) return Status.TIMEOUT;
        if (exception instanceof java.io.EOFException) return Status.EOF;
        return Status.ERROR;
    }

    public static String format(Status status, Exception exception) {
        String message;
        switch (status) {
            case CNXN: message = "CNXN (first response; not proof of authorization)"; break;
            case AUTH: message = "AUTH (first response; authorization not completed)"; break;
            case FAIL: message = "FAIL (ADB rejected the handshake)"; break;
            case EOF: message = "EOF (peer closed before a complete response)"; break;
            case TIMEOUT: message = "TIMEOUT (no ADB response)"; break;
            default: message = "ERROR (invalid or unexpected ADB response)"; break;
        }
        if (exception != null && exception.getMessage() != null) {
            message += "\n" + exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
        return message;
    }
}
