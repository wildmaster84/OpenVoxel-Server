package net.openvoxel.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server task scheduler, Bukkit-style, split by thread:
 *
 * <p><b>Sync tasks</b> ({@link #runLater}, {@link #runTimer}) run ON THE
 * SERVER SIM THREAD at 20 Hz -- the only place world, entity, and player
 * state may be touched without synchronization. Times are in server ticks
 * (1 tick = 50 ms).
 *
 * <p><b>Async tasks</b> ({@link #runAsync}) run on ONE SHARED POOL of 2
 * daemon threads for the whole server (low-core machines stay happy --
 * no per-plugin or per-task threads). Use them for blocking work: file
 * I/O, web requests, databases. NEVER touch world/entities/players from
 * an async task; hand results back to the sim thread with
 * {@code runLater(owner, callback, 0)}.
 *
 * <p>A throwing task is logged and cancelled -- it must not kill the sim
 * loop or the pool. A plugin's tasks are cancelled when it is disabled.
 */
public class Scheduler {
    private static final class Task {
        final int id;
        final Plugin owner;
        final Runnable body;
        long dueTick;
        final long period; // 0 = run once
        boolean cancelled;

        Task(int id, Plugin owner, Runnable body, long dueTick, long period) {
            this.id = id;
            this.owner = owner;
            this.body = body;
            this.dueTick = dueTick;
            this.period = period;
        }
    }

    private final List<Task> tasks = new ArrayList<>();
    private long currentTick;
    private int nextId = 1;

    /** One shared async pool for every plugin: 2 daemon threads, unbounded
     *  queue. Bounded threads by design -- low-end hosts do not have cores
     *  to spare, and an unburstable pool makes overload show up as queue
     *  delay instead of thread-count death. */
    private final ExecutorService asyncPool = Executors.newFixedThreadPool(2, new ThreadFactory() {
        private final AtomicInteger n = new AtomicInteger();
        @Override public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "openvoxel-async-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    });
    private final Map<Integer, Plugin> asyncOwners = new ConcurrentHashMap<>();
    private final Set<Integer> asyncCancelled = ConcurrentHashMap.newKeySet();

    // ---------- sync (sim thread) ----------

    /** Runs {@code task} once after {@code delayTicks} server ticks. */
    public synchronized int runLater(Plugin owner, Runnable task, long delayTicks) {
        return schedule(owner, task, Math.max(0, delayTicks), 0);
    }

    /** Runs {@code task} every {@code periodTicks} ticks, first run after
     *  {@code delayTicks}. */
    public synchronized int runTimer(Plugin owner, Runnable task, long delayTicks, long periodTicks) {
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be > 0");
        return schedule(owner, task, Math.max(0, delayTicks), periodTicks);
    }

    private int schedule(Plugin owner, Runnable task, long delay, long period) {
        if (task == null) throw new IllegalArgumentException("task cannot be null");
        int id = nextId++;
        tasks.add(new Task(id, owner, task, currentTick + delay, period));
        return id;
    }

    // ---------- async (shared pool) ----------

    /**
     * Runs {@code task} on the shared async pool as soon as a worker is
     * free. For blocking I/O only -- world/entity/player access is NOT
     * thread-safe from here; use {@code runLater(owner, cb, 0)} to get
     * back onto the sim thread with the result.
     * @return a task id usable with {@link #cancel(int)}
     */
    public int runAsync(Plugin owner, Runnable task) {
        if (task == null) throw new IllegalArgumentException("task cannot be null");
        int id;
        synchronized (this) { id = nextId++; }
        asyncOwners.put(id, owner);
        asyncPool.execute(() -> {
            try {
                if (!asyncCancelled.contains(id)) task.run();
            } catch (Throwable t) {
                System.out.println("[scheduler] async task " + id + " ("
                        + owner.getName() + ") failed:");
                t.printStackTrace();
            } finally {
                asyncOwners.remove(id);
                asyncCancelled.remove(id);
            }
        });
        return id;
    }

    // ---------- cancellation ----------

    public synchronized void cancel(int taskId) {
        for (Task t : tasks) {
            if (t.id == taskId) t.cancelled = true;
        }
        asyncCancelled.add(taskId); // harmless for sync ids
    }

    /** Cancels every task owned by the plugin (called on disable). Queued
     *  async tasks are skipped before they start; an already-running async
     *  task runs to completion. */
    public synchronized void cancelAll(Plugin owner) {
        for (Task t : tasks) {
            if (t.owner == owner) t.cancelled = true;
        }
        for (Map.Entry<Integer, Plugin> e : asyncOwners.entrySet()) {
            if (e.getValue() == owner) asyncCancelled.add(e.getKey());
        }
    }

    // ---------- server core only ----------

    /** Server core only: advance one sim tick and fire due sync tasks. A
     *  throwing task is logged and cancelled -- it must not kill the sim
     *  loop. */
    public synchronized void tick() {
        currentTick++;
        // Iterate a snapshot: a task body may schedule (or cancel) other
        // tasks -- mutating `tasks` mid-iteration is a CME. New tasks
        // land in the live list and fire on a later tick.
        for (Task t : new ArrayList<>(tasks)) {
            if (t.cancelled) { tasks.remove(t); continue; }
            if (currentTick < t.dueTick) continue;
            try {
                t.body.run();
            } catch (Throwable e) {
                System.out.println("[scheduler] task " + t.id + " ("
                        + t.owner.getName() + ") failed: " + e);
                t.cancelled = true;
            }
            if (t.cancelled || t.period == 0) tasks.remove(t);
            else t.dueTick = currentTick + t.period;
        }
    }

    /** Server core only: stop the async pool (server shutdown). Queued
     *  tasks are dropped; running tasks finish. */
    public void shutdown() {
        asyncPool.shutdown();
    }
}
