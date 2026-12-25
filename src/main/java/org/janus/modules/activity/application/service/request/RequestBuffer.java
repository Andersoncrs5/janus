package org.janus.modules.activity.application.service.request;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.activity.domain.request.RequestRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * The requests that are not in the database yet. When it is out for long, the newest ones are lost, and not the memory
 * that Janus needs to work.
 */
@ApplicationScoped
public class RequestBuffer {

    static final int CAPACITY = 20_000;
    static final int BATCH = 500;

    private final BlockingQueue<RequestRecord> waiting = new ArrayBlockingQueue<>(CAPACITY);
    private final Counter lost;

    @Inject
    public RequestBuffer(MeterRegistry meters) {
        this.lost = meters.counter("janus.request.records.lost");
    }

    public void add(RequestRecord request) {
        if (!waiting.offer(request)) {
            lose(1);
        }
    }

    /**
     * @return the oldest ones, which do not wait here anymore
     */
    public List<RequestRecord> take() {
        List<RequestRecord> batch = new ArrayList<>();
        waiting.drainTo(batch, BATCH);
        return batch;
    }

    public void lose(int howMany) {
        lost.increment(howMany);
    }
}
