package org.janus.modules.reliability.adapter.in.messaging;

import io.smallrye.common.annotation.Identifier;
import io.smallrye.reactive.messaging.kafka.KafkaConsumerRebalanceListener;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Default;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.common.TopicPartition;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Knows which partitions went to another instance. That one gets the commands that this one did not finish, so there is
 * no point in going on with them here.
 */
@Slf4j
@Default
@ApplicationScoped
@Identifier(CommandPartitions.NAME)
public class CommandPartitions implements KafkaConsumerRebalanceListener {

    static final String NAME = "commands";

    private final Set<TopicPartition> gone = ConcurrentHashMap.newKeySet();

    @Override
    public void onPartitionsAssigned(Consumer<?, ?> consumer, Collection<TopicPartition> partitions) {
        partitions.forEach(gone::remove);
        log.info("This instance takes the commands of {}", partitions);
    }

    /**
     * Kafka calls this one too when it takes the partitions away without asking.
     */
    @Override
    public void onPartitionsRevoked(Consumer<?, ?> consumer, Collection<TopicPartition> partitions) {
        gone.addAll(partitions);
        log.info("This instance does not take the commands of {} anymore", partitions);
    }

    boolean isGone(String topic, int partition) {
        return gone.contains(new TopicPartition(topic, partition));
    }
}
