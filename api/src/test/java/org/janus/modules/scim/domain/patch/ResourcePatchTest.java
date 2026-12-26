package org.janus.modules.scim.domain.patch;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.mockito.Mockito.inOrder;

@Tag("unit")
@DisplayName("Changes of a resource")
class ResourcePatchTest {

    private static final Map<String, Object> ANA = Map.of(
            "userName", "ana",
            "active", true,
            "name", Map.of("givenName", "Ana", "familyName", "Silva"),
            "emails", List.of(Map.of("value", "ana@example.com", "type", "work", "primary", true)));

    private static final Map<String, Object> TEAM = Map.of(
            "displayName", "Team",
            "members", List.of(Map.of("value", "one"), Map.of("value", "two")));

    private static PatchOperation operation(PatchAction action, @Nullable String path, @Nullable Object value) {
        return new PatchOperation(action, path, value);
    }

    private static PatchOperation add(@Nullable String path, Object value) {
        return operation(PatchAction.ADD, path, value);
    }

    private static PatchOperation replace(@Nullable String path, @Nullable Object value) {
        return operation(PatchAction.REPLACE, path, value);
    }

    private static PatchOperation remove(@Nullable String path) {
        return operation(PatchAction.REMOVE, path, null);
    }

    private static Map<String, Object> patch(ResourceType type, Map<String, Object> before, PatchOperation... changes) {
        Result<Map<String, Object>> result = ResourcePatch.apply(before, List.of(changes), type.getSchema());
        assertThat(result.isSuccess()).as(result.getError()).isTrue();
        return result.getData();
    }

    private static Map<String, Object> user(PatchOperation... changes) {
        return patch(ResourceType.USER, ANA, changes);
    }

    private static Map<String, Object> team(PatchOperation... changes) {
        return patch(ResourceType.GROUP, TEAM, changes);
    }

    private static List<Object> membersOf(Map<String, Object> group) {
        return group.get("members") instanceof List<?> members
                ? members.stream().<Object>map(member -> ((Map<?, ?>) member).get("value")).toList()
                : List.of();
    }

    private static Result<Map<String, Object>> refused(PatchOperation change) {
        return ResourcePatch.apply(ANA, List.of(change), ResourceType.USER.getSchema());
    }

    static Stream<PatchOperation> withoutANewPrimary() {
        return Stream.of(
                add("emails", Map.of("value", "new@example.com")),
                add("emails", Map.of("value", "new@example.com", "primary", false)),
                replace("emails[type eq \"home\"]", Map.of("value", "new@example.com")));
    }

    @Nested
    @DisplayName("of single values")
    class SingleValues {

        @ParameterizedTest(name = "{0}")
        @EnumSource(value = PatchAction.class, names = {"ADD", "REPLACE"})
        @DisplayName("put the new one in the place of the old one")
        void put(PatchAction action) {
            assertThat(user(operation(action, "userName", "bea"))).containsEntry("userName", "bea");
            assertThat(user(operation(action, "NAME.givenname", "Bea")))
                    .containsEntry("name", Map.of("givenName", "Bea", "familyName", "Silva"));
        }

        @Test
        @DisplayName("keep the parts that they do not mention")
        void someParts() {
            assertThat(user(replace("name", Map.of("familyName", "Souza"))))
                    .containsEntry("name", Map.of("givenName", "Ana", "familyName", "Souza"));
        }

        @Test
        @DisplayName("create what was not there")
        void create() {
            assertThat(patch(ResourceType.USER, Map.of("userName", "ana"), add("name.givenName", "Ana")))
                    .containsEntry("name", Map.of("givenName", "Ana"));
            assertThat(user(add("externalId", "42"))).containsEntry("externalId", "42");
        }

        @Test
        @DisplayName("take it away, also with a replacement by nothing")
        void takeAway() {
            assertThat(user(remove("name.givenName"))).containsEntry("name", Map.of("familyName", "Silva"));
            assertThat(user(remove("name.givenName"), remove("name.familyName"))).doesNotContainKey("name");
            assertThat(user(remove("name"))).doesNotContainKey("name");
            assertThat(user(replace("name", null))).doesNotContainKey("name");
            assertThat(user(remove("externalId"))).isEqualTo(ANA);
        }

        @Test
        @DisplayName("change what the value says when there is no path")
        void withoutPath() {
            assertThat(user(replace(null, Map.of("active", false, "userName", "bea"))))
                    .containsEntry("active", false)
                    .containsEntry("userName", "bea");
        }

        @Test
        @DisplayName("happen one after the other")
        void inOrder() {
            assertThat(user(replace("userName", "bea"), remove("externalId"), replace("userName", "caio")))
                    .containsEntry("userName", "caio");
        }

        @Test
        @DisplayName("leave the resource before them as it was")
        void original() {
            Map<String, Object> before = new HashMap<>(ANA);

            patch(ResourceType.USER, before, replace("name.givenName", "Bea"), remove("emails"));

            assertThat(before).isEqualTo(ANA);
        }
    }

    @Nested
    @DisplayName("of many values")
    class ManyValues {

        @Test
        @DisplayName("add the new ones, and none twice")
        void add() {
            assertThat(membersOf(team(ResourcePatchTest.add("members",
                    List.of(Map.of("value", "two"), Map.of("value", "three"))))))
                    .containsExactly("one", "two", "three");
        }

        @Test
        @DisplayName("take one alone as if it were a list")
        void single() {
            assertThat(membersOf(team(ResourcePatchTest.add("members", Map.of("value", "three")))))
                    .containsExactly("one", "two", "three");
        }

        @Test
        @DisplayName("put the new ones in the place of all")
        void replaceAll() {
            assertThat(membersOf(team(replace("members", List.of(Map.of("value", "three"))))))
                    .containsExactly("three");
            assertThat(membersOf(team(replace("members", List.of())))).isEmpty();
        }

        @Test
        @DisplayName("take away those of the filter")
        void removeSome() {
            assertThat(membersOf(team(remove("members[value eq \"one\"]")))).containsExactly("two");
            assertThat(membersOf(team(remove("members[value eq \"nobody\"]")))).containsExactly("one", "two");
        }

        @Test
        @DisplayName("take away all without a filter")
        void removeAll() {
            assertThat(membersOf(team(remove("members")))).isEmpty();
        }

        @Test
        @DisplayName("change a part only in those of the filter")
        void partOfSome() {
            assertThat(user(ResourcePatchTest.add("emails", Map.of("value", "home@example.com", "type", "home")),
                    replace("emails[type eq \"home\"].value", "new@example.com")))
                    .extractingByKey("emails", list(Map.class))
                    .extracting(email -> email.get("value"))
                    .containsExactly("ana@example.com", "new@example.com");
        }

        @Test
        @DisplayName("have one primary value, which is the last one that says so")
        void primary() {
            assertThat(user(ResourcePatchTest.add("emails", Map.of("value", "new@example.com", "primary", true))))
                    .extractingByKey("emails", list(Map.class))
                    .extracting(email -> email.get("value"), email -> email.get("primary"))
                    .containsExactly(tuple("ana@example.com", false), tuple("new@example.com", true));
        }

        @ParameterizedTest
        @MethodSource("org.janus.modules.scim.domain.patch.ResourcePatchTest#withoutANewPrimary")
        @DisplayName("keep the primary one when the new one says nothing about it, or that it is not")
        void stillPrimary(PatchOperation change) {
            assertThat(user(change)).extractingByKey("emails", list(Map.class))
                    .extracting(email -> email.get("value"), email -> email.get("primary"))
                    .contains(tuple("ana@example.com", true))
                    .doesNotContain(tuple("new@example.com", true));
        }

        @Test
        @DisplayName("keep the words of the one that is there already, and get the new ones")
        void sameValue() {
            assertThat(user(ResourcePatchTest.add("emails", Map.of("value", "ana@example.com", "type", "home"))))
                    .containsEntry("emails", List.of(
                            Map.of("value", "ana@example.com", "type", "home", "primary", true)));
        }

        @Test
        @DisplayName("lose a part, all of them, when the path does not say which")
        void partOfAll() {
            Map<String, Object> two = Map.of("userName", "ana", "emails", List.of(
                    Map.of("value", "ana@example.com", "type", "work"),
                    Map.of("value", "home@example.com", "type", "home")));

            assertThat(patch(ResourceType.USER, two, ResourcePatchTest.remove("emails.type")))
                    .containsEntry("emails", List.of(
                            Map.of("value", "ana@example.com"), Map.of("value", "home@example.com")));
            assertThat(patch(ResourceType.USER, two, ResourcePatchTest.remove("emails[type eq \"home\"].type")))
                    .containsEntry("emails", List.of(
                            Map.of("value", "ana@example.com", "type", "work"), Map.of("value", "home@example.com")));
        }
    }

    @Nested
    @DisplayName("that only the systems out there ask for")
    class Quirks {

        @Test
        @DisplayName("have a path inside of the value")
        void dottedNames() {
            assertThat(user(replace(null, Map.of("name.givenName", "Bea", "emails[type eq \"work\"].value", "b@x.org"))))
                    .containsEntry("name", Map.of("givenName", "Bea", "familyName", "Silva"))
                    .extractingByKey("emails", list(Map.class))
                    .extracting(email -> email.get("value")).containsExactly("b@x.org");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"False", "false", "FALSE"})
        @DisplayName("write a boolean as a text")
        void textForBoolean(String text) {
            assertThat(user(replace("active", text))).containsEntry("active", false);
        }

        @Test
        @DisplayName("change a value that is not there yet")
        void createsWhatTheFilterSays() {
            assertThat(patch(ResourceType.USER, Map.of("userName", "ana"),
                    add("emails[type eq \"work\"].value", "ana@example.com")))
                    .containsEntry("emails", List.of(Map.of("type", "work", "value", "ana@example.com")));
        }

        @Test
        @DisplayName("name in the value which members to remove")
        void removeWithValue() {
            assertThat(membersOf(team(operation(PatchAction.REMOVE, "members", List.of(Map.of("value", "one"))))))
                    .containsExactly("two");
        }

        @Test
        @DisplayName("send the id and other things that do not change")
        void idInTheValue() {
            assertThat(team(replace(null, Map.of("id", "42", "displayName", "New name", "meta", Map.of()))))
                    .containsEntry("displayName", "New name")
                    .doesNotContainKeys("id", "meta");
        }

        @Test
        @DisplayName("mention what Janus does not know")
        void unknown() {
            assertThat(user(replace("nickName", "Aninha"), add(null, Map.of("title", "Boss")),
                    add("urn:ietf:params:scim:schemas:extension:enterprise:2.0:User:department", "HR"),
                    remove("addresses[type eq \"work\"]")))
                    .isEqualTo(ANA);
        }
    }

    @Nested
    @DisplayName("are refused")
    class Refusals {

        @Test
        @DisplayName("when nothing says what to remove")
        void removeEverything() {
            assertThat(refused(remove(null))).returns("noTarget", Result::getCode);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"id", "meta.created", "groups", "groups[value eq \"1\"]"})
        @DisplayName("when only Janus decides about it: ")
        void readOnly(String path) {
            assertThat(refused(replace(path, "1"))).returns("mutability", Result::getCode);
            assertThat(refused(remove(path))).returns("mutability", Result::getCode);
        }

        @Test
        @DisplayName("when the value is of another type")
        void wrongType() {
            assertThat(refused(replace("active", "maybe"))).returns("invalidValue", Result::getCode)
                    .returns("'active' is of the type boolean, and this is not", Result::getError);
            assertThat(refused(replace("userName", 5))).returns("invalidValue", Result::getCode);
            assertThat(refused(replace("userName", Map.of("value", "a")))).returns("invalidValue", Result::getCode);
            assertThat(refused(replace("name", "Ana"))).returns("invalidValue", Result::getCode);
            assertThat(refused(replace(null, "Ana"))).returns("invalidValue", Result::getCode);
        }

        @Test
        @DisplayName("when nothing is what the filter looks for, and the filter does not say what it would be")
        void noTarget() {
            assertThat(refused(replace("emails[value co \"@example.org\"].type", "work")))
                    .returns("noTarget", Result::getCode);
        }

        @Test
        @DisplayName("when nobody understands the path")
        void malformedPath() {
            assertThat(refused(replace("emails[type", "a"))).returns("invalidPath", Result::getCode);
        }

        @Test
        @DisplayName("together, when one of them is")
        void allOrNothing() {
            assertThat(ResourcePatch.apply(ANA, List.of(replace("userName", "bea"), remove(null)),
                    ResourceType.USER.getSchema()).isFailure()).isTrue();
        }
    }
}
