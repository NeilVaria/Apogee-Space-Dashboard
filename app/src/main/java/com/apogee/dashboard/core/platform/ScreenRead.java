package com.apogee.dashboard.core.platform;

/** Mutate on main. IO may only check whether a queued request still belongs to this screen. */
public final class ScreenRead {
    private volatile int token;
    private boolean pending;
    private boolean interrupted;

    public int begin() {
        pending = true;
        interrupted = false;
        return ++token;
    }

    public boolean current(int request) { return request == token; }

    public void complete(int request) {
        if (current(request)) pending = false;
    }

    public void pause() {
        interrupted |= pending;
        pending = false;
        token++;
    }

    /** Resume only the cache read, never repeat the user's network action or preference edit. */
    public boolean resumeCache() {
        boolean reload = interrupted;
        interrupted = false;
        return reload;
    }

    public void cancel() {
        token++;
        pending = false;
        interrupted = false;
    }
}
