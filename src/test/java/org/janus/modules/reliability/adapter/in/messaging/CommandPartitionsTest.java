package org.janus.modules.reliability.adapter.in.messaging;

import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("CommandPartitions")
class CommandPartitionsTest {

    private static final TopicPartition FIRST = new TopicPartition("janus.commands", 0);
    private static final TopicPartition SECOND = new TopicPartition("janus.commands", 1);

    private final CommandPartitions partitions = new CommandPartitions();

    @Test
    @DisplayName("know which ones went to another instance, until they come back")
    void gone() {
        partitions.onPartitionsAssigned(null, List.of(FIRST, SECOND));
        assertThat(partitions.isGone("janus.commands", 0)).isFalse();

        partitions.onPartitionsRevoked(null, List.of(FIRST));
        assertThat(partitions.isGone("janus.commands", 0)).isTrue();
        assertThat(partitions.isGone("janus.commands", 1)).isFalse();

        partitions.onPartitionsAssigned(null, List.of(FIRST));
        assertThat(partitions.isGone("janus.commands", 0)).isFalse();
    }

    @Test
    @DisplayName("know the ones too that Kafka took away without asking")
    void lost() {
        partitions.onPartitionsLost(null, List.of(SECOND));

        assertThat(partitions.isGone("janus.commands", 1)).isTrue();
    }

    @Test
    @DisplayName("say nothing against the topics where commands wait")
    void others() {
        assertThat(partitions.isGone("janus.commands.retry_10000", 0)).isFalse();
    }
}
