package org.janus.modules.apikey.adapter.in.schedule;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.job.JobReport;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("WarnOfExpiringApiKeysJob")
class WarnOfExpiringApiKeysJobTest extends BaseTest {

    @Inject
    WarnOfExpiringApiKeysJob job;
    @Inject
    ApiKeyRepository apiKeys;
    @Test
    @DisplayName("tells the owner that a key stops working, while there is time to change it, and only once")
    void warnsTheOwner() {
        UserEntity owner = initUser();
        owner.setIsEmailVerified(true);
        userRepository.save(owner);
        ApiKeyEntity key = ApiKeySamples.keyOf(owner.getId(), ApiKeySecret.generate(), "users:read");
        key.setCreatedAt(OffsetDateTime.now().minusDays(80));
        key.setExpiresAt(LocalDate.now().plusDays(5).atTime(10, 30).atOffset(ZoneOffset.UTC));
        apiKeys.insert(key);

        assertThat(job.run()).isEqualTo(JobReport.done("1 keys stop working soon"));

        String when = DateTimeFormatter.ofPattern("d MMMM uuuu 'at' HH:mm 'UTC'", Locale.ENGLISH).format(key.getExpiresAt());
        assertThat(lastMailTo(owner.getEmail(), "One of your API keys stops working soon").getText())
                .contains("The API key that starts with " + key.getStart() + " works until " + when + ".");

        mailbox.clear();
        assertThat(job.run()).isEqualTo(JobReport.done("0 keys stop working soon"));
        sendEmails.execute();
        assertThat(mailbox.getMailsSentTo(owner.getEmail())).isEmpty();
    }
}
