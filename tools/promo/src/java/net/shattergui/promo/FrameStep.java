package net.shattergui.promo;

final class FrameStep {
    private final Object lock = new Object();
    private boolean active;
    private boolean scriptTurn;
    private Runnable task;
    private Throwable error;
    private boolean done;

    void begin() {
        synchronized (lock) {
            active = true;
            scriptTurn = false;
        }
    }

    void end() {
        synchronized (lock) {
            active = false;
            lock.notifyAll();
        }
    }

    void frameStart() {
        synchronized (lock) {
            if (!active) {
                return;
            }
            scriptTurn = true;
            lock.notifyAll();
            try {
                while (active && scriptTurn) {
                    if (task != null) {
                        Runnable run = task;
                        task = null;
                        Throwable thrown = null;
                        try {
                            run.run();
                        } catch (Throwable t) {
                            thrown = t;
                        }
                        error = thrown;
                        done = true;
                        lock.notifyAll();
                        continue;
                    }
                    lock.wait(200);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    void run(Runnable action) {
        synchronized (lock) {
            awaitTurn();
            task = action;
            done = false;
            error = null;
            lock.notifyAll();
            while (!done) {
                if (!active) {
                    throw new IllegalStateException("frame stepping ended");
                }
                waitLock();
            }
            Throwable thrown = error;
            error = null;
            if (thrown instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (thrown instanceof Error fatal) {
                throw fatal;
            }
            if (thrown != null) {
                throw new IllegalStateException(thrown);
            }
        }
    }

    void endFrame() {
        synchronized (lock) {
            awaitTurn();
            scriptTurn = false;
            lock.notifyAll();
            awaitTurn();
        }
    }

    private void awaitTurn() {
        while (!scriptTurn) {
            if (!active) {
                throw new IllegalStateException("frame stepping ended");
            }
            waitLock();
        }
    }

    private void waitLock() {
        try {
            lock.wait(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
