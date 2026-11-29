package net.shattergui.test.gt;

import net.minecraft.client.Minecraft;

import java.util.function.BooleanSupplier;

public final class Lockstep {
    private static final Object LOCK = new Object();
    private static volatile boolean active;
    private static Thread testThread;
    private static Runnable task;
    private static Throwable taskError;
    private static boolean taskDone;
    private static boolean advance;
    private static boolean atBoundary;
    private static boolean runningTask;
    private static long ticks;
    private static volatile boolean serverGated;
    private static int serverPermits;
    private static long serverTicks;

    private Lockstep() {
    }

    public static void start(Thread thread) {
        synchronized (LOCK) {
            testThread = thread;
            active = true;
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            active = false;
            LOCK.notifyAll();
        }
    }

    public static boolean active() {
        return active;
    }

    public static boolean stepping() {
        return active && !runningTask;
    }

    public static long ticks() {
        return ticks;
    }

    public static void clientBoundary() {
        if (!active || runningTask || Thread.currentThread() == testThread) {
            return;
        }
        try {
            while (true) {
                Runnable run;
                synchronized (LOCK) {
                    atBoundary = true;
                    LOCK.notifyAll();
                    while (active && task == null && !advance) {
                        LOCK.wait(1000);
                    }
                    if (!active || advance) {
                        advance = false;
                        atBoundary = false;
                        ticks++;
                        LOCK.notifyAll();
                        return;
                    }
                    run = task;
                    task = null;
                }
                runningTask = true;
                Throwable error = null;
                try {
                    run.run();
                } catch (Throwable t) {
                    error = t;
                } finally {
                    runningTask = false;
                }
                synchronized (LOCK) {
                    taskError = error;
                    taskDone = true;
                    LOCK.notifyAll();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            synchronized (LOCK) {
                atBoundary = false;
                LOCK.notifyAll();
            }
        }
    }

    private static void awaitBoundary() throws InterruptedException {
        while (!atBoundary) {
            if (!active) {
                throw new IllegalStateException("the client stopped");
            }
            LOCK.wait(1000);
        }
    }

    static void runOnClient(Runnable action) {
        if (Thread.currentThread() != testThread) {
            action.run();
            return;
        }
        synchronized (LOCK) {
            try {
                awaitBoundary();
                taskError = null;
                taskDone = false;
                task = action;
                LOCK.notifyAll();
                while (!taskDone) {
                    if (!active) {
                        throw new IllegalStateException("the client stopped");
                    }
                    LOCK.wait(1000);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            Throwable error = taskError;
            taskError = null;
            if (error instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (error instanceof Error fatal) {
                throw fatal;
            }
            if (error != null) {
                throw new IllegalStateException(error);
            }
        }
    }

    static void gateServer(boolean gated) {
        synchronized (LOCK) {
            serverGated = gated;
            serverPermits = 0;
            LOCK.notifyAll();
        }
    }

    public static void serverTickStart(BooleanSupplier runTask) {
        while (serverGated && stepping()) {
            synchronized (LOCK) {
                if (serverPermits > 0) {
                    serverPermits--;
                    return;
                }
            }
            if (!runTask.getAsBoolean()) {
                synchronized (LOCK) {
                    try {
                        LOCK.wait(5);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }
    }

    public static void serverTickEnd() {
        synchronized (LOCK) {
            serverTicks++;
            LOCK.notifyAll();
        }
    }

    static void waitTick() {
        synchronized (LOCK) {
            try {
                awaitBoundary();
                long before = ticks;
                boolean syncServer = serverGated && !Minecraft.getInstance().isPaused();
                long serverBefore = serverTicks;
                if (syncServer) {
                    serverPermits++;
                }
                advance = true;
                LOCK.notifyAll();
                while (ticks == before) {
                    if (!active) {
                        throw new IllegalStateException("the client stopped");
                    }
                    LOCK.wait(1000);
                }
                awaitBoundary();
                long deadline = System.currentTimeMillis() + 2000;
                while (syncServer && serverGated && serverTicks == serverBefore && System.currentTimeMillis() < deadline) {
                    LOCK.wait(50);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    static Minecraft client() {
        return Minecraft.getInstance();
    }
}
