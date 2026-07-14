package com.ytoaa.firetvshizukustarter;

/** Pure, TV-readable result for one endpoint comparison. */
public final class EndpointDiagnosticResult {
    private final String label;
    private final ProbeResult.Status tcpStatus;
    private final AdbHandshakeResult.Status handshakeStatus;
    private final Exception exception;

    public EndpointDiagnosticResult(String label, ProbeResult.Status tcpStatus,
            AdbHandshakeResult.Status handshakeStatus, Exception exception) {
        this.label = label;
        this.tcpStatus = tcpStatus;
        this.handshakeStatus = handshakeStatus;
        this.exception = exception;
    }

    public String format() {
        StringBuilder message = new StringBuilder(label)
                .append("\nTCP: ").append(tcpStatus.name());
        if (handshakeStatus != null) message.append("\nADB: ").append(handshakeStatus.name());
        if (exception != null && exception.getMessage() != null) {
            message.append("\n").append(exception.getClass().getSimpleName())
                    .append(": ").append(exception.getMessage());
        }
        return message.toString();
    }
}