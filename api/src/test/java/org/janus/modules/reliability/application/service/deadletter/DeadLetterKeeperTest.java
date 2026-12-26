package org.janus.modules.reliability.application.service.deadletter;

import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.support.CapturedLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.DeadLetterSamples.letter;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("DeadLetterKeeper")
class DeadLetterKeeperTest {

    @Mock
    DeadLetterRepository repository;
    @InjectMocks
    DeadLetterKeeper keeper;

    @Test
    @DisplayName("keeps a letter and says in the log where it is, but not what is in it")
    void keeps() {
        DeadLetter letter = letter("doors");

        try (CapturedLog log = new CapturedLog(DeadLetterKeeper.class)) {
            keeper.keep(letter);

            assertThat(log.lines()).singleElement().asString()
                    .contains(letter.id().toString(), "doors", "door.opened", "It is too large")
                    .doesNotContain("times");
        }
        verify(repository).insert(letter);
    }

    @Test
    @DisplayName("does not let what somebody sent write a line of its own in the log")
    void oneLine() {
        DeadLetter letter = letter("doors", "door\nINFO Ana logged in", "550 <ana@example.com>\r\nis gone");

        try (CapturedLog log = new CapturedLog(DeadLetterKeeper.class)) {
            keeper.keep(letter);

            assertThat(log.lines()).singleElement().asString()
                    .contains("door INFO Ana logged in", "550 <…@example.com>  is gone")
                    .doesNotContain("\n", "\r", "ana@");
        }
    }
}
