package org.janus.modules.identity.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.out.EmailLinkRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("EmailLinkRepositoryJdbc")
class EmailLinkRepositoryJdbcTest extends BaseTest {

    private static final OffsetDateTime NOW = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

    @Inject
    EmailLinkRepository repository;

    private EmailLink linkOf(UserEntity user, LinkPurpose purpose, String hash) {
        EmailLink link = new EmailLink(user.getId(), purpose, "mailbox@example.org");
        repository.insert(link, hash, NOW);
        return link;
    }

    private static String anyHash() {
        return SecretTokens.hash(UUID.randomUUID().toString());
    }

    @Test
    @DisplayName("finds a link by its token and by what it is for, until it expires")
    void finds() {
        String hash = anyHash();
        EmailLink link = linkOf(initUser(), LinkPurpose.CHOOSE_PASSWORD, hash);

        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, hash, NOW.minusSeconds(1))).contains(link);
        assertThat(repository.findForUpdate(LinkPurpose.CONFIRM_EMAIL, hash, NOW.minusSeconds(1))).isEmpty();
        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, anyHash(), NOW.minusSeconds(1))).isEmpty();
        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, hash, NOW)).isEmpty();
    }

    @Test
    @DisplayName("finds no link of an account that is not active or was deleted")
    void unusableAccount() {
        UserEntity inactive = initUser();
        UserEntity deleted = initUser();
        String ofInactive = anyHash();
        String ofDeleted = anyHash();
        linkOf(inactive, LinkPurpose.CHOOSE_PASSWORD, ofInactive);
        linkOf(deleted, LinkPurpose.CHOOSE_PASSWORD, ofDeleted);

        inactive.setIsActive(false);
        userRepository.save(inactive);
        userRepository.deleteById(deleted.getId());

        for (String hash : List.of(ofInactive, ofDeleted)) {
            assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, hash, NOW.minusSeconds(1))).isEmpty();
        }
    }

    @Test
    @DisplayName("forgets the links of one user that are for one thing")
    void deletes() {
        UserEntity user = initUser();
        String password = anyHash();
        String email = anyHash();
        String ofAnother = anyHash();
        linkOf(user, LinkPurpose.CHOOSE_PASSWORD, password);
        linkOf(user, LinkPurpose.CONFIRM_EMAIL, email);
        linkOf(initUser(), LinkPurpose.CHOOSE_PASSWORD, ofAnother);

        repository.delete(user.getId(), Set.of(LinkPurpose.CHOOSE_PASSWORD));

        OffsetDateTime before = NOW.minusSeconds(1);
        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, password, before)).isEmpty();
        assertThat(repository.findForUpdate(LinkPurpose.CONFIRM_EMAIL, email, before)).isPresent();
        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, ofAnother, before)).isPresent();
    }

    @Test
    @DisplayName("forgets the links of one user that went to other addresses")
    void deletesOtherAddresses() {
        UserEntity user = initUser();
        OffsetDateTime before = NOW.minusSeconds(1);
        String toTheNewOne = anyHash();
        String toTheOldOne = anyHash();
        String ofAnother = anyHash();
        repository.insert(new EmailLink(user.getId(), LinkPurpose.CONFIRM_EMAIL, "new@example.org"), toTheNewOne, NOW);
        linkOf(user, LinkPurpose.CHOOSE_PASSWORD, toTheOldOne);
        linkOf(initUser(), LinkPurpose.CHOOSE_PASSWORD, ofAnother);

        repository.deleteOtherAddresses(user.getId(), "new@example.org");

        assertThat(repository.findForUpdate(LinkPurpose.CONFIRM_EMAIL, toTheNewOne, before)).isPresent();
        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, toTheOldOne, before)).isEmpty();
        assertThat(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, ofAnother, before)).isPresent();
    }
}
