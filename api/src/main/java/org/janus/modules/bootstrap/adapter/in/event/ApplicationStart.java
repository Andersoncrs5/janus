package org.janus.modules.bootstrap.adapter.in.event;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.bootstrap.port.in.ICreateFirstRecordsUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class ApplicationStart {

    private final ICreateFirstRecordsUseCase firstRecords;

    void prepare(@Observes StartupEvent start) {
        firstRecords.execute();
    }
}
