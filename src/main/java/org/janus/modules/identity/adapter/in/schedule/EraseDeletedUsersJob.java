package org.janus.modules.identity.adapter.in.schedule;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.identity.port.in.personal.IEraseDeletedUsersUseCase;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class EraseDeletedUsersJob implements Job {

    private final IEraseDeletedUsersUseCase eraseUsers;

    @Override
    public String name() {
        return "erase-deleted-users";
    }

    @Override
    public String description() {
        return "Forgets who the users were that were deleted some time ago";
    }

    /**
     * Each user is a transaction, so that a problem with one does not keep the others.
     */
    @Override
    public JobReport run() {
        long erased = 0;
        Set<UUID> failed = new HashSet<>();
        List<UUID> batch = eraseUsers.find();
        while (!failed.containsAll(batch)) {
            for (UUID user : batch) {
                if (failed.contains(user)) {
                    continue;
                }
                try {
                    eraseUsers.erase(user);
                    erased++;
                } catch (RuntimeException problem) {
                    failed.add(user);
                    log.error("Could not erase the user {}", user, problem);
                }
            }
            batch = eraseUsers.find();
        }
        return failed.isEmpty()
                ? JobReport.done(erased + " users forgotten")
                : JobReport.failed("%d users forgotten, but not %d others".formatted(erased, failed.size()));
    }
}
