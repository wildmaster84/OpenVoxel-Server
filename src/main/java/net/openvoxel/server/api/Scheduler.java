package net.openvoxel.server.api;

/**
 * Server task scheduler, split by thread:
 *
 * <p><b>Sync tasks</b> ({@link #runLater}, {@link #runTimer}) run ON THE
 * SERVER SIM THREAD at 20 Hz — the only place world, entity, and player
 * state may be touched without synchronization. Times are in server ticks
 * (1 tick = 50 ms).
 *
 * <p><b>Async tasks</b> ({@link #runAsync}) run on ONE SHARED POOL of 2
 * daemon threads for the whole server. Use them for blocking work: file
 * I/O, web requests, databases. NEVER touch world/entities/players from
 * an async task; hand results back to the sim thread with
 * {@code runLater(owner, callback, 0)}.
 *
 * <p>A throwing task is logged and cancelled — it must not kill the sim
 * loop or the pool. A plugin's tasks are cancelled when it is disabled.
 */
public interface Scheduler {

    /** Runs {@code task} once after {@code delayTicks} server ticks. */
    int runLater(Plugin owner, Runnable task, long delayTicks);

    /** Runs {@code task} every {@code periodTicks} ticks, first run after
     *  {@code delayTicks}. */
    int runTimer(Plugin owner, Runnable task, long delayTicks, long periodTicks);

    /**
     * Runs {@code task} on the shared async pool as soon as a worker is
     * free. For blocking I/O only — world/entity/player access is NOT
     * thread-safe from here; use {@code runLater(owner, cb, 0)} to get
     * back onto the sim thread with the result.
     * @return a task id usable with {@link #cancel(int)}
     */
    int runAsync(Plugin owner, Runnable task);

    /** Cancels one task (sync or async) by id. */
    void cancel(int taskId);

    /** Cancels every task owned by the plugin (called on disable). Queued
     *  async tasks are skipped before they start; an already-running async
     *  task runs to completion. */
    void cancelAll(Plugin owner);
}
