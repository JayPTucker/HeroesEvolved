package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;

import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Where the long work on a build is done: working a copy out, drawing it up, finding it ground, breaking it up. A great one takes
 * seconds of each, and the game's own background threads are the ones that make the land: on a machine with three of them, two
 * busy with a town left the server waiting for a chunk for over five seconds. These are the mod's own, let go of when idle.
 */
public final class BuildWork {
    public static final Executor AWAY = pool();

    private BuildWork() {}

    private static Executor pool() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 20, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), run -> {
            Thread t = new Thread(run, HeroesEvolved.MOD_ID + "-builds");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.setContextClassLoader(BuildWork.class.getClassLoader());
            return t;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }
}
