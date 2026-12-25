package org.janus.shared.infrastructure.persistence.personal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("PersonalData")
class PersonalDataTest {

    @Test
    @DisplayName("names the table and its columns as the API does")
    void names() {
        PersonalData data = PersonalData.deleted("social_logins")
                .copying("created_at", "label AS account", "CAST(used_at AS DATE) AS last_day");

        assertThat(data.name()).isEqualTo("socialLogins");
        assertThat(data.namedColumns()).containsExactly(
                "created_at AS \"createdAt\"", "label AS \"account\"", "CAST(used_at AS DATE) AS \"lastDay\"");
    }

    @Test
    @DisplayName("goes away with the user, unless there is a reason for it to stay")
    void fates() {
        assertThat(PersonalData.deleted("passkeys"))
                .returns(false, PersonalData::stays)
                .returns(null, PersonalData::change)
                .returns("user_id = me", PersonalData::whose)
                .returns(List.of(), PersonalData::copied);
        assertThat(PersonalData.changed("users", "email = NULL"))
                .returns(false, PersonalData::stays)
                .returns("email = NULL", PersonalData::change);
        assertThat(PersonalData.kept("sessions", "The law says so"))
                .returns(true, PersonalData::stays)
                .returns("The law says so", PersonalData::staying);
    }
}
