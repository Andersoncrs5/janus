package org.janus.modules.reliability.application.service.command;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.janus.modules.reliability.domain.command.CommandTopics;
import org.janus.shared.infrastructure.properties.CommandProperties;

/**
 * Makes the topics of the commands out of the settings.
 */
@ApplicationScoped
public class CommandTopicsProducer {

    @Produces
    @Singleton
    public CommandTopics commandTopics(CommandProperties properties) {
        return new CommandTopics(properties.retryTopics(), properties.deadLetterTopic());
    }
}
