package org.janus.modules.audit.application.service.chain;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.SignedPlace;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.domain.security.SignaturePort;

import java.util.Locale;
import java.util.Optional;

/**
 * Keeps the ends of the chain with a signature, so that nobody can cut a part of it and move the end.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ChainEnds {

    private final AuditChainRepository repository;
    private final SignaturePort signer;

    /**
     * @return empty when there is none, and also when somebody else wrote it
     */
    public Optional<ChainPlace> find(ChainEnd end) {
        return repository.findEnd(end)
                .filter(signed -> signer.isRight(signed.signature(), textOf(signed.place()), purposeOf(end)))
                .map(SignedPlace::place);
    }

    public void move(ChainEnd end, ChainPlace place) {
        repository.saveEnd(end, place, signer.sign(textOf(place), purposeOf(end)));
    }

    private static String textOf(ChainPlace place) {
        return place.position() + " " + place.hash();
    }

    private static String purposeOf(ChainEnd end) {
        return "audit-chain-" + end.name().toLowerCase(Locale.ROOT);
    }
}
