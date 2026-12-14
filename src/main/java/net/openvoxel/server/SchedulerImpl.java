package net.openvoxel.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.Scheduler;

/**
 * Server-internal Scheduler implementation. The tick loop and pool
 * shutdown are server-core only; plugins only see {@link Scheduler}.
 */
public class SchedulerImpl implements Scheduler {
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
     *  queue. Bounded threads by design — low-end hosts do not have cores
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

    @Override public synchronized int runLater(Plugin owner, Runnable task, long delayTicks) {
        return schedule(owner, task, Math.max(0, delayTicks), 0);
    }

    @Override public synchronized int runTimer(Plugin owner, Runnable task, long delayTicks, long periodTicks) {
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

    @Override public int runAsync(Plugin owner, Runnable task) {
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

    @Override public synchronized void cancel(int taskId) {
        for (Task t : tasks) {
            if (t.id == taskId) t.cancelled = true;
        }
        asyncCancelled.add(taskId); // harmless for sync ids
    }

    @Override public synchronized void cancelAll(Plugin owner) {
        for (Task t : tasks) {
            if (t.owner == owner) t.cancelled = true;
        }
        for (Map.Entry<Integer, Plugin> e : asyncOwners.entrySet()) {
            if (e.getValue() == owner) asyncCancelled.add(e.getKey());
        }
    }

    // ---------- server core only ----------

    /** Server core only: advance one sim tick and fire due sync tasks. A
     *  throwing task is logged and cancelled — it must not kill the sim
     *  loop. */
    public synchronized void tick() {
        currentTick++;
        // Iterate a snapshot: a task body may schedule (or cancel) other
        // tasks — mutating `tasks` mid-iteration is a CME. New tasks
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
