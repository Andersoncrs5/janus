package org.janus.modules.reliability.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterFilterDTO;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.page.Page;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.DeadLetterSamples.letter;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("DeadLetterRepositoryJdbc")
class DeadLetterRepositoryJdbcTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00Z");

    @Inject
    DeadLetterRepository repository;

    private DeadLetter insert(DeadLetter letter) {
        repository.insert(letter);
        return letter;
    }

    private static DeadLetterFilterDTO of(String queue) {
        DeadLetterFilterDTO filter = new DeadLetterFilterDTO();
        filter.setQueue(queue);
        return filter;
    }

    @Test
    @DisplayName("keeps everything about a letter, and has it only once")
    void keeps() {
        DeadLetter letter = insert(letter("doors"));
        assertThat(repository.findById(letter.id())).contains(letter);

        DeadLetter again = new DeadLetter(letter.id(), "doors", letter.type(), null, letter.payload(),
                "It is still too large", letter.createdAt(), letter.diedAt().plusHours(1), null);
        insert(again);

        assertThat(repository.findAll(of("doors")).getContent()).singleElement()
                .returns("It is still too large", DeadLetter::reason)
                .returns(again.diedAt(), DeadLetter::diedAt);
    }

    @Test
    @DisplayName("counts the letters that nobody was warned of, each one only once")
    void warns() {
        repository.markWarned(NOW.minusDays(1));
        assertThat(repository.findLastWarning()).isNotEqualTo(Optional.of(NOW));
        DeadLetter door = insert(letter("doors"));
        insert(letter("doors"));
        insert(letter("roofs"));

        assertThat(repository.markWarned(NOW)).isEqualTo(Map.of("doors", 2L, "roofs", 1L));

        assertThat(repository.findLastWarning()).contains(NOW);
        assertThat(repository.markWarned(NOW.plusHours(1))).isEmpty();
        assertThat(repository.findLastWarning()).contains(NOW);

        insert(door);
        assertThat(repository.markWarned(NOW.plusHours(2))).as("it came back").isEqualTo(Map.of("doors", 1L));
    }

    @Test
    @DisplayName("does not count a warning that could not be delivered, which would cause the next one")
    void warningAboutWarning() {
        repository.markWarned(NOW.minusDays(1));
        DeadLetter sample = letter("emails");
        insert(new DeadLetter(sample.id(), "emails", DeadLettersFound.NEWS, null, sample.payload(), sample.reason(),
                sample.createdAt(), sample.diedAt(), null));

        assertThat(repository.markWarned(NOW)).isEmpty();
    }

    @Test
    @DisplayName("gives a letter only to the first who takes it")
    void takes() {
        DeadLetter letter = insert(letter("doors"));

        assertThat(repository.findForUpdate(letter.id())).contains(letter);
        assertThat(repository.findForUpdate(letter.id())).isEmpty();
        assertThat(repository.findById(letter.id())).isEmpty();
    }

    @Test
    @DisplayName("finds the letters of a queue, by what they are and what they are about, the last ones first")
    void filters() {
        DeadLetter first = insert(letter("doors"));
        DeadLetter last = insert(new DeadLetter(UUID.randomUUID(), "doors", "door.closed", "window", "{}", "no",
                first.createdAt().plusMinutes(1), first.diedAt(), null));
        insert(letter("roofs"));

        assertThat(repository.findAll(of("doors")).getContent()).containsExactly(last, first);

        DeadLetterFilterDTO filter = of("doors");
        filter.setType("door.closed");
        assertThat(repository.findAll(filter).getContent()).containsExactly(last);
        filter.setSubject("door");
        assertThat(repository.findAll(filter).getContent()).isEmpty();

        DeadLetterFilterDTO small = of("doors");
        small.setSize(1);
        small.setPage(1);
        assertThat(repository.findAll(small))
                .returns(List.of(first), Page::getContent)
                .returns(2L, Page::getTotalElements);
    }

    @Test
    @DisplayName("lists the oldest letters of a queue, which go again first")
    void oldest() {
        DeadLetter first = insert(letter("doors"));
        insert(new DeadLetter(UUID.randomUUID(), "doors", "door.closed", "window", "{}", "no",
                first.createdAt().plusMinutes(1), first.diedAt(), null));

        assertThat(repository.findOldest("doors", 1)).containsExactly(first.id());
    }
}
