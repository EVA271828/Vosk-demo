package com.tiny;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class ThreadTool {

    public static final ThreadPoolExecutor cpuThreadPoolExecutor;
    public static final ThreadPoolExecutor ioThreadPoolExecutor;

    static {

        // 获取cpu核心数量
        int cpuCoreCount = Runtime.getRuntime().availableProcessors() / 2;
        cpuThreadPoolExecutor = new ThreadPoolExecutor(cpuCoreCount, cpuCoreCount, 1, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100), Executors.defaultThreadFactory(),
                new ThreadPoolExecutor.CallerRunsPolicy());
        ioThreadPoolExecutor = new ThreadPoolExecutor(cpuCoreCount * 2, cpuCoreCount * 2, 1, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(200), Executors.defaultThreadFactory(),
                new ThreadPoolExecutor.CallerRunsPolicy());
    }
}
