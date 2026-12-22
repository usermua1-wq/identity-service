package com.devteria.identity_service.querylog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded queue between the threads that handle requests and the shipper. Never blocks: when the log service is down
 * for long and the queue is full, new records are dropped and counted instead of slowing the app.
 */
public class QueryLogBuffer {
    private final BlockingQueue<RequestEvent> queue;
    private final AtomicLong dropped = new AtomicLong();

    public QueryLogBuffer(int capacity) {
        this.queue = new ArrayBlockingQueue<>(Math.max(capacity, 1));
    }

    public void offer(RequestEvent event) {
        if (!queue.offer(event)) {
            dropped.incrementAndGet();
        }
    }

    public void addDropped(int count) {
        dropped.addAndGet(count);
    }

    public List<RequestEvent> drain(int max) {
        List<RequestEvent> out = new ArrayList<>(Math.min(max, queue.size()));
        queue.drainTo(out, max);
        return out;
    }

    public int size() {
        return queue.size();
    }

    /** Records lost so far (queue full or a failed send). */
    public long dropped() {
        return dropped.get();
    }
}
