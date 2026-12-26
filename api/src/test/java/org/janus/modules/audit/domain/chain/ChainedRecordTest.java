package org.janus.modules.audit.domain.chain;

import org.janus.modules.audit.AuditSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ChainedRecord")
class ChainedRecordTest {

    private final List<ChainedRecord> chain = AuditSamples.chain("door.opened", "door.closed");

    @Test
    @DisplayName("comes after the last one, and knows its hash")
    void place() {
        assertThat(chain.getFirst().previous()).isEqualTo(ChainPlace.START);
        assertThat(chain.getFirst().place().position()).isOne();
        assertThat(chain.getLast().previous()).isEqualTo(chain.getFirst().place());
        assertThat(chain.getLast().place().position()).isEqualTo(2);
    }

    @Test
    @DisplayName("has a hash that everybody can calculate, today and in years")
    void hash() {
        assertThat(chain).extracting(ChainedRecord::hash).containsExactly(
                "jHBZMiZvGCB7po6jNUSGxPrTlHNVJe9LxovWDu8hr50", "z7V_ZCkYoLaysGH4ly6KUsoH5MDVmxbPhppVXmBUCE0");
        assertThat(chain).allMatch(ChainedRecord::hasRightHash);
    }

    @Test
    @DisplayName("does not have the right hash anymore after it changes or moves")
    void changed() {
        ChainedRecord last = chain.getLast();
        SignedRecord other = AuditSamples.signed("window.closed");

        assertThat(new ChainedRecord(other, last.previous(), last.hash()).hasRightHash()).isFalse();
        assertThat(new ChainedRecord(last.signed(), new ChainPlace(2, last.previous().hash()), last.hash())
                .hasRightHash()).isFalse();
        assertThat(new ChainedRecord(last.signed(), new ChainPlace(1, "other"), last.hash()).hasRightHash()).isFalse();
    }

    @Test
    @DisplayName("becomes a line of JSON that ends with its hash, which comes from what is before it")
    void toJson() {
        assertThat(chain.getLast().toJson()).isEqualTo("""
                {"position":2,"previousHash":"%s","occurredAt":"2030-01-01T10:00:00.123456Z","event":"door.closed",\
                "outcome":"SUCCESS","actorType":"SYSTEM","data":{},"hash":"%s"}"""
                .formatted(chain.getFirst().hash(), chain.getLast().hash()));
    }
}
