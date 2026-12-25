package org.janus.modules.scim.domain.schema;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

/**
 * The kinds of resources that other systems take care of.
 */
@Getter
@RequiredArgsConstructor
public enum ResourceType {

    USER("User", "Users", "Who may log in", new ResourceSchema(
            "urn:ietf:params:scim:schemas:core:2.0:User", "User", "Who may log in", List.of(
            Attribute.text("userName", "How the other system calls the user. The e-mail, until it says something else")
                    .required(true).unique(true).build(),
            Attribute.complex("name", "The parts of the name",
                    Attribute.text("formatted", "The whole name").build(),
                    Attribute.text("givenName", "The first name").build(),
                    Attribute.text("familyName", "The last name").build()).build(),
            Attribute.text("displayName", "The name that others see, which is the same as name.formatted").build(),
            Attribute.of(AttributeType.BOOLEAN, "active", "Whether the user may log in").build(),
            Attribute.text("password", "What the user logs in with. Without it, they get a link to choose one")
                    .caseExact(true).mutability(Mutability.WRITE_ONLY).returned(Returned.NEVER).build(),
            Attribute.complex("emails", "What the user logs in with, which is one address. Of several, the primary one",
                    Attribute.text("value", "The address").build(),
                    Attribute.text("type", "What it is for").canonicalValues(List.of("work", "home", "other")).build(),
                    Attribute.of(AttributeType.BOOLEAN, "primary", "Whether it is the one that counts").build())
                    .multiValued(true).unique(true).build(),
            Attribute.complex("groups", "Where the user is. To change it, change the group",
                    Attribute.text("value", "The group").caseExact(true).mutability(Mutability.READ_ONLY).build(),
                    Attribute.of(AttributeType.REFERENCE, "$ref", "Where to read the group").caseExact(true)
                            .referenceTypes(List.of("Group")).mutability(Mutability.READ_ONLY).build(),
                    Attribute.text("display", "The name of the group").mutability(Mutability.READ_ONLY).build())
                    .multiValued(true).mutability(Mutability.READ_ONLY).build()))),

    GROUP("Group", "Groups", "Users who get the same roles", new ResourceSchema(
            "urn:ietf:params:scim:schemas:core:2.0:Group", "Group", "Users who get the same roles", List.of(
            Attribute.text("displayName", "The name").required(true).unique(true).build(),
            Attribute.complex("members", "Who is in it",
                    Attribute.text("value", "The user").caseExact(true).mutability(Mutability.IMMUTABLE).build(),
                    Attribute.of(AttributeType.REFERENCE, "$ref", "Where to read the user").caseExact(true)
                            .referenceTypes(List.of("User")).mutability(Mutability.IMMUTABLE).build(),
                    Attribute.text("type", "What the member is").canonicalValues(List.of("User"))
                            .mutability(Mutability.IMMUTABLE).build())
                    .multiValued(true).build())));

    private final String name;

    /**
     * Where they are, after the address of the protocol.
     */
    private final String path;

    private final String description;

    // Java writes the name of an enum, never what is in it
    @SuppressWarnings("PMD.NonSerializableClass")
    private final ResourceSchema schema;
}
