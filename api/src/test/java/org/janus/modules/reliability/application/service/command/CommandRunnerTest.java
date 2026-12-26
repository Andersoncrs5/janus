package org.janus.modules.reliability.application.service.command;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotNull;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.command.Commands;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.StrictJson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.CommandSamples.command;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CommandRunner")
class CommandRunnerTest {

    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private static final Caller SHOP = Caller.builder()
            .type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).permissions(Set.of("doors:open")).build();
    private static final UUID DOOR = UUID.randomUUID();

    record OpenDoor(@NotNull UUID doorId, boolean wide) {
    }

    @Mock
    BiFunction<OpenDoor, Caller, Result<UUID>> work;

    private CommandRunner runner;

    @BeforeEach
    void setUp() {
        Commands doors = () -> List.of(
                new CommandHandler<>("door.open", "doors:open", OpenDoor.class, work),
                new CommandHandler<>("door.break", "doors:break", OpenDoor.class, work));
        runner = new CommandRunner(List.of(doors), new StrictJson(new ObjectMapper()), VALIDATORS.getValidator());
    }

    @AfterAll
    static void close() {
        VALIDATORS.close();
    }

    @Test
    @DisplayName("gives a command to who knows how to do it, and who is behind it")
    void runs() {
        when(work.apply(new OpenDoor(DOOR, true), SHOP)).thenReturn(Result.created(DOOR));

        assertThat(runner.run(command("door.open", "{\"doorId\": \"" + DOOR + "\", \"wide\": true}"), SHOP))
                .returns(true, Result::isSuccess)
                .returns(DOOR, Result::getData);
    }

    static Stream<Arguments> refused() {
        String data = "{\"doorId\": \"" + DOOR + "\"}";
        return Stream.of(
                argumentSet("nobody knows", command("door.paint", data), 400, "unknown_command",
                        "There is no command door.paint"),
                argumentSet("needs a permission that the application does not have", command("door.break", data),
                        403, null, "This needs the permission doors:break"),
                argumentSet("has something else than what it needs", command("door.open", "{\"doorId\": 7.5}"),
                        400, "invalid_data", "The data of door.open cannot be read"),
                argumentSet("leaves something out", command("door.open", "{}"), 400, null, "doorId"));
    }

    @ParameterizedTest
    @MethodSource("refused")
    @DisplayName("refuses a command that")
    void refuses(Command command, int status, @Nullable String code, String reason) {
        Result<UUID> answer = runner.run(command, SHOP);

        assertThat(answer).returns(status, Result::getStatus).returns(code, Result::getCode);
        assertThat(Refusals.reasonOf(answer)).contains(reason);
        verifyNoInteractions(work);
    }
}
