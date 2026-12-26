package org.janus.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.metadata.PropertyDescriptor;
import org.janus.modules.authorization.adapter.in.messaging.AccessCommands;
import org.janus.modules.authorization.application.dto.access.PermissionsOfRoleDTO;
import org.janus.modules.authorization.application.dto.access.RolesOfUserDTO;
import org.janus.modules.authorization.application.dto.group.GroupStateDTO;
import org.janus.modules.authorization.application.dto.group.GroupsOfUserDTO;
import org.janus.modules.authorization.application.dto.permission.PermissionDTO;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.identity.adapter.in.messaging.UserCommands;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.modules.notification.application.dto.message.NotificationMessageDTO;
import org.janus.modules.notification.domain.message.Channel;
import org.janus.modules.oauth.application.dto.client.OAuthClientDTO;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.InternalEvent;
import org.janus.support.EveryEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

/**
 * The document that other systems generate their code from says the same as the code of Janus.
 */
@Tag("unit")
@Tag("contract")
@DisplayName("src/main/resources/META-INF/asyncapi.yaml")
class AsyncApiTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final Set<Class<?>> NEEDED = Set.of(NotNull.class, NotBlank.class, NotEmpty.class);
    private static JsonNode document;

    @BeforeAll
    static void readDocument() throws IOException {
        document = MAPPER.valueToTree(new Yaml().load(Files.readString(Path.of("src/main/resources/META-INF/asyncapi.yaml"))));
    }

    /**
     * @return what a message says about one type
     */
    private static JsonNode payloadOf(String address, String type) {
        JsonNode channel = valuesOf(document.get("channels"))
                .filter(candidate -> candidate.get("address").asText().equals(address))
                .findFirst().orElseThrow(() -> new AssertionError("There is no channel " + address));
        return valuesOf(channel.get("messages"))
                .map(message -> resolve(message).get("payload"))
                .filter(payload -> textsOf(payload.at("/properties/type/enum")).contains("org.janus." + type))
                .findFirst().orElseThrow(() -> new AssertionError("The channel " + address + " has no " + type));
    }

    private static JsonNode resolve(JsonNode node) {
        return node.has("$ref") ? document.at(node.get("$ref").asText().substring(1)) : node;
    }

    private static Stream<JsonNode> valuesOf(JsonNode node) {
        return node.propertyStream().map(Map.Entry::getValue);
    }

    private static List<String> textsOf(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).map(JsonNode::asText).toList();
    }

    private static Set<String> fieldsOf(JsonNode schema) {
        return resolve(schema).get("properties").propertyStream().map(Map.Entry::getKey).collect(toSet());
    }

    private static Set<String> fieldsOf(Class<?> type) {
        SerializationConfig config = MAPPER.getSerializationConfig();
        return config.introspect(config.constructType(type)).findProperties().stream()
                .map(BeanPropertyDefinition::getName).collect(toSet());
    }

    static Stream<Arguments> events() {
        Set<String> internal = EveryEvent.typesOf(InternalEvent.class).collect(toSet());
        return EveryEvent.of(DomainEvent.class)
                .filter(event -> !internal.contains(event.type()))
                .map(event -> argumentSet(event.type(), event));
    }

    @ParameterizedTest
    @MethodSource("events")
    @DisplayName("has everything that an event says: ")
    void event(DomainEvent event) {
        String kind = event.type().substring(0, event.type().indexOf('.'));

        JsonNode data = payloadOf("janus." + kind, event.type()).at("/properties/data");

        assertThat(fieldsOf(data)).containsAll(fieldsOf(event.getClass())).contains("actor");
    }

    @Test
    @DisplayName("has no event that never comes")
    void noDeadEvents() {
        Set<String> real = Stream.of(
                EveryEvent.typesOf(DomainEvent.class),
                states().map(state -> state.get()[0] + ".snapshot"),
                Arrays.stream(Channel.values()).map(Channel::type))
                .flatMap(Function.identity()).map("org.janus."::concat).collect(toSet());

        Set<String> described = valuesOf(document.get("channels"))
                .filter(channel -> !channel.get("address").asText().equals("janus.commands"))
                .flatMap(channel -> valuesOf(channel.get("messages")))
                .flatMap(message -> textsOf(resolve(message).at("/payload/properties/type/enum")).stream())
                .collect(toSet());

        assertThat(real).containsAll(described);
    }

    static Stream<Arguments> states() {
        return Stream.of(
                Arguments.of("user", UserDTO.class),
                Arguments.of("role", RoleDTO.class),
                Arguments.of("permission", PermissionDTO.class),
                Arguments.of("user-role", RolesOfUserDTO.class),
                Arguments.of("role-permission", PermissionsOfRoleDTO.class),
                Arguments.of("group", GroupStateDTO.class),
                Arguments.of("group-member", GroupsOfUserDTO.class),
                Arguments.of("oauth-client", OAuthClientDTO.class));
    }

    @ParameterizedTest
    @MethodSource("states")
    @DisplayName("says how things look after an event")
    void state(String kind, Class<?> state) {
        JsonNode data = payloadOf("janus." + kind, kind + ".snapshot").at("/properties/data");

        assertThat(fieldsOf(data.at("/properties/state/oneOf/0"))).isEqualTo(fieldsOf(state));
    }

    @ParameterizedTest
    @EnumSource
    @DisplayName("has everything that a notification says, in the topic of each channel: ")
    void notification(Channel channel) {
        String topic = "janus." + channel.type().substring("notification.".length()) + ".notify";

        JsonNode data = resolve(payloadOf(topic, channel.type()).at("/properties/data"));

        assertThat(fieldsOf(data)).isEqualTo(fieldsOf(NotificationMessageDTO.class));
        assertThat(fieldsOf(data.at("/properties/recipient")))
                .isEqualTo(fieldsOf(NotificationMessageDTO.Recipient.class));
        assertThat(fieldsOf(data.at("/properties/content"))).isEqualTo(fieldsOf(NotificationMessageDTO.Content.class));
        assertThat(fieldsOf(data.at("/properties/content/properties/action")))
                .isEqualTo(fieldsOf(NotificationMessageDTO.Link.class));
    }

    static Stream<Arguments> commands() {
        return Stream.of(new UserCommands(null, null), new AccessCommands(null, null, null))
                .flatMap(module -> module.handlers().stream())
                .map(command -> argumentSet(command.type(), command));
    }

    @ParameterizedTest
    @MethodSource("commands")
    @DisplayName("has everything that a command needs: ")
    void command(CommandHandler<?> command) {
        JsonNode data = payloadOf("janus.commands", command.type()).at("/properties/data");

        Set<String> fields = fieldsOf(command.dataType());
        // Where a command keeps the fields that it refuses
        fields.remove("unknown");
        assertThat(fieldsOf(data)).isEqualTo(fields);
        assertThat(textsOf(resolve(data).path("required")))
                .as("what nobody may leave out").containsExactlyInAnyOrderElementsOf(neededIn(command.dataType()));
    }

    private static List<String> neededIn(Class<?> type) {
        return VALIDATOR.getConstraintsForClass(type).getConstrainedProperties().stream()
                .filter(property -> property.getConstraintDescriptors().stream()
                        .anyMatch(constraint -> NEEDED.contains(constraint.getAnnotation().annotationType())))
                .map(PropertyDescriptor::getPropertyName)
                .toList();
    }
}
