package com.exam.app;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * A clock that can be moved forward, used by the demo and tests to jump past an exam's
 * deadline without waiting for real time to pass.
 */
public final class AdjustableClock extends Clock {

    private volatile Instant now; // volatile: a change made by one thread is seen by all

    public AdjustableClock(Instant start) {
        this.now = start;
    }

    public void advance(Duration duration) {
        now = now.plus(duration);
    }

    @Override
    public Instant instant() {
        return now;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    // Two adjustable clocks are only "equal" if they are the same object: each one can be
    // moved independently, so equal times now would not mean equal times later.
    @Override
    public boolean equals(Object other) {
        return this == other;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }
}
