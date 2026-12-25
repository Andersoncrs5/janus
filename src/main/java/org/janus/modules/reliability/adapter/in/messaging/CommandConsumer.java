package org.janus.modules.reliability.adapter.in.messaging;

import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.janus.modules.reliability.port.in.command.IReceiveCommandUseCase;
import org.janus.shared.domain.retry.DoublingDelay;
import org.janus.shared.domain.security.ApplicationTokens;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.security.access.BearerToken;
import org.janus.shared.infrastructure.security.access.RequestCaller;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Takes the commands that applications send through Kafka, one after the other. Each one has the access token of the
 * application in the header {@code authorization}, as a request to the API has.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class CommandConsumer {

    private static final String AUTHORIZATION = "authorization";
    private static final int ATTEMPTS = 5;
    private static final DoublingDelay WAIT = new DoublingDelay(Duration.ofSeconds(1), Duration.ofMinutes(1));

    private final ApplicationTokens tokens;
    private final IReceiveCommandUseCase receiveCommand;
    private final RequestCaller requestCaller;
    private final Pause pause;

    /**
     * Returns only when the command is safe, because Kafka forgets it then.
     */
    @Incoming("commands")
    @Blocking
    @ActivateRequestContext
    public void receive(ConsumerRecord<String, String> message) {
        int attempt = 1;
        while (!isDone(message, attempt)) {
            pause.last(WAIT.after(attempt));
            attempt = attempt == ATTEMPTS ? 1 : attempt + 1;
        }
    }

    private boolean isDone(ConsumerRecord<String, String> message, int attempt) {
        try {
            requestCaller.setCaller(senderOf(message));
            receiveCommand.execute(message.value(), requestCaller.getCaller());
            return true;
        } catch (RuntimeException problem) {
            log.warn("Attempt {} to do a command failed", attempt, problem);
            return attempt == ATTEMPTS && isGivenUp(message);
        }
    }

    private boolean isGivenUp(ConsumerRecord<String, String> message) {
        try {
            receiveCommand.giveUp(message.value(), requestCaller.getCaller());
            return true;
        } catch (RuntimeException problem) {
            log.error("A command can neither be done nor given up, so Janus goes on trying", problem);
            return false;
        }
    }

    private @Nullable Caller senderOf(ConsumerRecord<String, String> message) {
        Header header = message.headers().lastHeader(AUTHORIZATION);
        String token = header == null ? null : BearerToken.in(new String(header.value(), StandardCharsets.UTF_8));
        return token == null ? null : tokens.holderOf(token).orElse(null);
    }
}
