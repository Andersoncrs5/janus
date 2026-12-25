package org.janus.modules.reliability.adapter.in.schedule;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.outbox.ISendSnapshotUseCase;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.domain.result.Result;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Has no schedule: an operator starts it when there is a new system.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SendSnapshotJob implements Job {

    private final ISendSnapshotUseCase sendSnapshot;

    @Override
    public String name() {
        return "send-snapshot";
    }

    @Override
    public String description() {
        return "Tells other systems through Kafka how everything is now, for the ones that start to listen";
    }

    @Override
    public JobReport run() {
        Result<Map<String, Long>> told = sendSnapshot.execute();
        return told.isFailure()
                ? JobReport.failed(told.getError())
                : JobReport.done("Told how everything is: " + told.getData().entrySet().stream()
                        .map(kind -> kind.getValue() + " of " + kind.getKey())
                        .collect(Collectors.joining(", ")));
    }
}
