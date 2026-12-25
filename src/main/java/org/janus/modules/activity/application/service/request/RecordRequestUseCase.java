package org.janus.modules.activity.application.service.request;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.port.in.request.IRecordRequestUseCase;
import org.janus.shared.infrastructure.properties.RequestLogProperties;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class RecordRequestUseCase implements IRecordRequestUseCase {

    private final RequestLogProperties properties;
    private final RequestBuffer buffer;

    @Override
    public void execute(RequestRecord request) {
        if (properties.skip().stream().anyMatch(request.path()::startsWith)) {
            return;
        }
        if (properties.lines()) {
            // Every line of the log already says for whom
            log.info("{} {} {} in {} ms, from {}",
                    request.method(), request.path(), request.status(), request.millis(),
                    request.client() == null ? "an unknown address" : request.client().ipAddress());
        }
        if (properties.save()) {
            buffer.add(request);
        }
    }
}
