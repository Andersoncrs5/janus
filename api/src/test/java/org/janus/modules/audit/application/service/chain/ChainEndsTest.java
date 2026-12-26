package org.janus.modules.audit.application.service.chain;

import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.SignedPlace;
import org.janus.modules.audit.port.out.AuditChainRepository;
import org.janus.shared.domain.security.SignaturePort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ChainEnds")
class ChainEndsTest {

    private static final ChainPlace PLACE = new ChainPlace(42, "the-hash");

    @Mock
    AuditChainRepository repository;

    @Spy
    SignaturePort signer = AuditSamples.signer();

    @InjectMocks
    ChainEnds ends;

    @Captor
    ArgumentCaptor<String> signature;

    private String signatureOf(ChainEnd end) {
        ends.move(end, PLACE);
        verify(repository).saveEnd(eq(end), eq(PLACE), signature.capture());
        return signature.getValue();
    }

    @Test
    @DisplayName("are kept with a signature")
    void find() {
        String right = signatureOf(ChainEnd.NEWEST);
        when(repository.findEnd(ChainEnd.NEWEST)).thenReturn(Optional.of(new SignedPlace(PLACE, right)));

        assertThat(ends.find(ChainEnd.NEWEST)).contains(PLACE);
    }

    @Test
    @DisplayName("are worth nothing when somebody else wrote them")
    void changed() {
        String right = signatureOf(ChainEnd.NEWEST);

        when(repository.findEnd(ChainEnd.NEWEST)).thenReturn(
                Optional.empty(),
                Optional.of(new SignedPlace(new ChainPlace(40, "the-hash"), right)),
                Optional.of(new SignedPlace(new ChainPlace(42, "other-hash"), right)));
        when(repository.findEnd(ChainEnd.FORGOTTEN)).thenReturn(Optional.of(new SignedPlace(PLACE, right)));

        assertThat(ends.find(ChainEnd.NEWEST)).as("there is none").isEmpty();
        assertThat(ends.find(ChainEnd.NEWEST)).as("another position").isEmpty();
        assertThat(ends.find(ChainEnd.NEWEST)).as("another hash").isEmpty();
        assertThat(ends.find(ChainEnd.FORGOTTEN)).as("copied from the other end").isEmpty();
    }
}
