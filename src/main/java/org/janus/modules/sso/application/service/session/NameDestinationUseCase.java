package org.janus.modules.sso.application.service.session;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.sso.port.in.session.INameDestinationUseCase;
import org.janus.modules.sso.port.out.DestinationNames;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class NameDestinationUseCase implements INameDestinationUseCase {

    private final List<DestinationNames> names;

    public NameDestinationUseCase(@All List<DestinationNames> names) {
        this.names = names;
    }

    @Override
    public Optional<String> execute(String path) {
        return names.stream().map(known -> known.nameOf(path)).flatMap(Optional::stream).findFirst();
    }
}
