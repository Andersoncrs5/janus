package org.janus.modules.activity.application.service.request;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.port.in.request.ISaveRequestsUseCase;
import org.janus.modules.activity.port.out.RequestLogRepository;
import org.janus.shared.domain.exception.UnavailableException;

import java.util.List;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class SaveRequestsUseCase implements ISaveRequestsUseCase {

    private final RequestBuffer buffer;
    private final RequestLogRepository repository;

    /**
     * What the database could not take because it was out goes first the next time.
     */
    private List<RequestRecord> batch = List.of();

    @Override
    public synchronized void execute() {
        while (hasMore()) {
            try {
                repository.insertAll(batch);
            } catch (UnavailableException out) {
                throw out;
            } catch (RuntimeException problem) {
                log.error("{} requests cannot be saved, so Janus goes on without them", batch.size(), problem);
                buffer.lose(batch.size());
            }
            batch = List.of();
        }
    }

    private boolean hasMore() {
        if (batch.isEmpty()) {
            batch = buffer.take();
        }
        return !batch.isEmpty();
    }
}
