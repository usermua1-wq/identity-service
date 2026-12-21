package com.devteria.identity_service.querylog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded queue between the threads that run queries and the shipper. Never blocks: when the log service is down
 * for long and the queue is full, new queries are dropped and counted instead of slowing the app.
 */
public class QueryLogBuffer {
    private final BlockingQueue<QueryEvent> queue;
    private final AtomicLong dropped = new AtomicLong();

    public QueryLogBuffer(int capacity) {
        this.queue = new ArrayBlockingQueue<>(Math.max(capacity, 1));
    }

    public void offer(QueryEvent event) {
        if (!queue.offer(event)) {
            dropped.incrementAndGet();
        }
    }

    public void addDropped(int count) {
        dropped.addAndGet(count);
    }

    public List<QueryEvent> drain(int max) {
        List<QueryEvent> out = new ArrayList<>(Math.min(max, queue.size()));
        queue.drainTo(out, max);
        return out;
    }

    public int size() {
        return queue.size();
    }

    /** Queries lost so far (queue full, too many in one request, or a failed send). */
    public long dropped() {
        return dropped.get();
    }
}
