package com.ytoaa.firetvshizukustarter;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

public final class ProbeResult {
    public enum Status { CONNECTED, REFUSED, TIMEOUT, ERROR }

    private ProbeResult() { }

    public static Status classify(Exception exception) {
        if (exception instanceof SocketTimeoutException) return Status.TIMEOUT;
        if (exception instanceof ConnectException) return Status.REFUSED;
        return Status.ERROR;
    }

    public static String format(Status status, Exception exception) {
        String detail = exception == null ? "" : exception.getClass().getSimpleName()
                + (exception.getMessage() == null ? "" : ": " + exception.getMessage());
        return status.name() + (detail.isEmpty() ? "" : "\n" + detail);
    }
}
