package org.janus.modules.apikey.adapter.in.schedule;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("Jobs of the API keys")
class ApiKeyJobsTest extends BaseTest {

    @Inject
    ApiKeyJobs jobs;
    @Inject
    ApiKeyRepository apiKeys;
    @Inject
    JdbcExecutor jdbc;

    private void warn() {
        jdbc.execute(new SqlStatement("DELETE FROM shedlock", List.of()));
        jobs.warnOfExpiringKeys();
    }

    @Test
    @DisplayName("tell the owner that a key stops working, while there is time to change it, and only once")
    void warnsTheOwner() {
        UserEntity owner = initUser();
        owner.setIsEmailVerified(true);
        userRepository.save(owner);
        ApiKeyEntity key = ApiKeySamples.keyOf(owner.getId(), ApiKeySecret.generate(), "users:read");
        key.setCreatedAt(OffsetDateTime.now().minusDays(80));
        key.setExpiresAt(LocalDate.now().plusDays(5).atTime(10, 30).atOffset(ZoneOffset.UTC));
        apiKeys.insert(key);

        warn();

        String when = DateTimeFormatter.ofPattern("d MMMM uuuu 'at' HH:mm 'UTC'", Locale.ENGLISH).format(key.getExpiresAt());
        assertThat(lastMailTo(owner.getEmail(), "One of your API keys stops working soon").getText())
                .contains("The API key that starts with " + key.getStart() + " works until " + when + ".");

        mailbox.clear();
        warn();
        sendEmails.execute();
        assertThat(mailbox.getMailsSentTo(owner.getEmail())).isEmpty();
    }
}
