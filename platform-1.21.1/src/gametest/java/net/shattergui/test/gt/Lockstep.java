package net.shattergui.test.gt;

import net.minecraft.client.Minecraft;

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
        synchronized (LOCK) {
            atBoundary = true;
            LOCK.notifyAll();
            try {
                while (active) {
                    if (task != null) {
                        Runnable run = task;
                        task = null;
                        runningTask = true;
                        try {
                            run.run();
                        } catch (Throwable t) {
                            taskError = t;
                        } finally {
                            runningTask = false;
                        }
                        taskDone = true;
                        LOCK.notifyAll();
                        continue;
                    }
                    if (advance) {
                        advance = false;
                        break;
                    }
                    LOCK.wait(1000);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                atBoundary = false;
                ticks++;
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

    static void waitTick() {
        synchronized (LOCK) {
            try {
                awaitBoundary();
                long before = ticks;
                advance = true;
                LOCK.notifyAll();
                while (ticks == before) {
                    if (!active) {
                        throw new IllegalStateException("the client stopped");
                    }
                    LOCK.wait(1000);
                }
                awaitBoundary();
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
