package com.ytoaa.firetvshizukustarter;

import static org.junit.Assert.assertEquals;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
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
}
