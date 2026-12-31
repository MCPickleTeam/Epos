package net.picklejar.ignemadferrum.worldgen.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;

final class Crew {
    private static final int WORKERS = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
    private static final int SHARES = WORKERS * 3;
    static final int FEW = 48;
    private static final Executor AHEAD = pool("IAF road planner");
    private static final Executor HANDS = pool("IAF road surveyor");

    private Crew() {
    }

    private static Executor pool(String name) {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(WORKERS, WORKERS, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), work -> {
            Thread thread = new Thread(work, name);
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    static void ahead(Runnable work) {
        AHEAD.execute(work);
    }

    static <T, R> List<R> each(List<T> all, int few, Function<T, R> work) {
        if (all.size() < few) {
            return all.stream().map(work).toList();
        }
        List<FutureTask<List<R>>> shares = new ArrayList<>();
        int size = Math.ceilDiv(all.size(), SHARES);
        for (int from = 0; from < all.size(); from += size) {
            List<T> share = all.subList(from, Math.min(all.size(), from + size));
            shares.add(new FutureTask<>(() -> share.stream().map(work).toList()));
        }
        shares.stream().skip(1).forEach(HANDS::execute);
        List<R> found = new ArrayList<>(all.size());
        shares.forEach(share -> found.addAll(done(share)));
        return found;
    }

    static double[] each(int count, int few, IntToDoubleFunction work) {
        return each(IntStream.range(0, count).boxed().toList(), few, work::applyAsDouble).stream().mapToDouble(Double::doubleValue).toArray();
    }

    static <V> V done(FutureTask<V> task) {
        task.run();
        boolean interrupted = false;
        try {
            while (true) {
                try {
                    return task.get();
                } catch (InterruptedException exception) {
                    interrupted = true;
                } catch (ExecutionException exception) {
                    throw new IllegalStateException(exception.getCause());
                }
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
