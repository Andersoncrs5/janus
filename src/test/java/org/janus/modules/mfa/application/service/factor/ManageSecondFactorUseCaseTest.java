package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollmentDTO;
import org.janus.modules.mfa.application.dto.factor.RecoveryCodesDTO;
import org.janus.modules.mfa.application.dto.factor.SecondFactorDTO;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.event.RecoveryCodesRenewed;
import org.janus.modules.mfa.domain.event.SecondFactorDisabled;
import org.janus.modules.mfa.domain.factor.MfaFactorType;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageSecondFactorUseCase")
class ManageSecondFactorUseCaseTest {

    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("ana@janus.org").build();
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);

    @Mock
    MfaFactorRepository factors;

    @Mock
    AuthenticatorSecrets secrets;

    @Mock
    SecondFactorCodes codes;

    @Mock
    SecondFactorActivation activation;

    @Mock
    RecoveryCodes recoveryCodes;

    @Mock
    IFindUserByIdUseCase findUserById;

    @Spy
    BrandProperties brand = ConfigMappings.of(BrandProperties.class, Map.of("janus.brand.name", "My company"));

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManageSecondFactorUseCase useCase;

    @Captor
    ArgumentCaptor<MfaFactorEntity> stored;

    private static MfaFactorEntity factor(OffsetDateTime enabledAt) {
        return MfaFactorEntity.builder()
                .id(UUID.randomUUID())
                .userId(USER.getId())
                .friendlyName("phone")
                .enabledAt(enabledAt)
                .build();
    }

    private MfaFactorEntity given(MfaFactorEntity factor) {
        when(factors.findByUserId(USER.getId())).thenReturn(Optional.ofNullable(factor));
        return factor;
    }

    private MfaFactorEntity givenLocked(MfaFactorEntity factor) {
        when(factors.findByUserIdForUpdate(USER.getId())).thenReturn(Optional.ofNullable(factor));
        return factor;
    }

    private void assertAlreadyEnabled(Result<?> result) {
        assertThat(result)
                .returns(409, Result::getStatus)
                .returns("mfa_already_enabled", Result::getCode);
        verify(factors, never()).save(any());
    }

    @Nested
    @DisplayName("enroll")
    class Enroll {

        @Test
        @DisplayName("stores a new secret, which is not enabled yet, and tells the app how to use it")
        void enrolls() {
            givenLocked(null);
            when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));

            EnrollmentDTO enrollment = useCase.enroll(USER.getId(), new EnrollDTO("phone")).getData();

            TotpSecret secret = new TotpSecret(enrollment.secret());
            InOrder order = inOrder(secrets, factors);
            order.verify(secrets).store(eq(secret), stored.capture());
            order.verify(factors).save(stored.getValue());
            assertThat(stored.getValue())
                    .returns(USER.getId(), MfaFactorEntity::getUserId)
                    .returns(MfaFactorType.TOTP, MfaFactorEntity::getType)
                    .returns("phone", MfaFactorEntity::getFriendlyName)
                    .returns(false, MfaFactorEntity::isEnabled);
            assertThat(enrollment.uri()).isEqualTo(secret.uri("My company", "ana@janus.org"));
        }

        @Test
        @DisplayName("replaces the secret that was not confirmed")
        void replaces() {
            MfaFactorEntity factor = givenLocked(factor(null));
            when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));

            assertThat(useCase.enroll(USER.getId(), new EnrollDTO("tablet")).isSuccess()).isTrue();

            verify(secrets).store(any(), same(factor));
            verify(factors).save(factor);
            assertThat(factor.getFriendlyName()).isEqualTo("tablet");
        }

        @Test
        @DisplayName("does not replace the app that is in use")
        void alreadyEnabled() {
            givenLocked(factor(NOW));

            assertAlreadyEnabled(useCase.enroll(USER.getId(), new EnrollDTO(null)));

            verifyNoInteractions(secrets);
        }
    }

    @Nested
    @DisplayName("confirm")
    class Confirm {

        @Test
        @DisplayName("enables the app after it gives a right code, and answers with the recovery codes")
        void confirms() {
            MfaFactorEntity factor = given(factor(null));
            when(codes.check(factor, "123456")).thenReturn(Result.ok());
            when(activation.enable(factor)).thenReturn(List.of("a", "b"));

            assertThat(useCase.confirm(USER.getId(), "123456").getData())
                    .isEqualTo(new RecoveryCodesDTO(List.of("a", "b")));

            InOrder order = inOrder(codes, activation);
            order.verify(codes).check(factor, "123456");
            order.verify(activation).enable(factor);
        }

        @Test
        @DisplayName("enables nothing with a wrong code")
        void wrongCode() {
            MfaFactorEntity factor = given(factor(null));
            when(codes.check(factor, "123456")).thenReturn(Result.forbidden("wrong"));

            assertThat(useCase.confirm(USER.getId(), "123456").getError()).isEqualTo("wrong");

            verifyNoInteractions(activation);
        }

        @Test
        @DisplayName("needs an app that was added and not confirmed yet")
        void nothingToConfirm() {
            given(null);
            assertThat(useCase.confirm(USER.getId(), "123456").getStatus()).isEqualTo(404);

            given(factor(NOW));
            assertAlreadyEnabled(useCase.confirm(USER.getId(), "123456"));

            verifyNoInteractions(codes);
        }
    }

    @Test
    @DisplayName("disable forgets the app and the recovery codes of the user, if they have them, and tells the others")
    void disables() {
        when(factors.deleteByUserId(USER.getId())).thenReturn(1, 0);

        assertThat(useCase.disable(USER.getId()).isSuccess()).isTrue();
        assertThat(useCase.disable(USER.getId()).getStatus()).isEqualTo(404);

        InOrder order = inOrder(recoveryCodes, events);
        order.verify(recoveryCodes).forget(USER.getId());
        order.verify(events).fire(new SecondFactorDisabled(USER.getId()));
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("renewRecoveryCodes gives new codes to who has an app, and tells the others")
    void renewsRecoveryCodes() {
        givenLocked(factor(NOW));
        when(recoveryCodes.renew(USER.getId())).thenReturn(List.of("c"));

        assertThat(useCase.renewRecoveryCodes(USER.getId()).getData()).isEqualTo(new RecoveryCodesDTO(List.of("c")));
        verify(events).fire(new RecoveryCodesRenewed(USER.getId()));
    }

    @Test
    @DisplayName("renewRecoveryCodes gives nothing to who has no app, or did not confirm it")
    void nothingToRecover() {
        for (MfaFactorEntity factor : Arrays.asList(null, factor(null))) {
            givenLocked(factor);

            assertThat(useCase.renewRecoveryCodes(USER.getId()))
                    .returns(409, Result::getStatus)
                    .returns("mfa_not_enabled", Result::getCode);
        }
        verifyNoInteractions(recoveryCodes, events);
    }

    @Test
    @DisplayName("find tells whether the second factor is enabled, and nothing about an app that was not confirmed")
    void finds() {
        given(factor(NOW));
        when(recoveryCodes.countLeft(USER.getId())).thenReturn(7L);
        assertThat(useCase.find(USER.getId())).isEqualTo(new SecondFactorDTO(true, "phone", NOW, 7));

        given(factor(null));
        assertThat(useCase.find(USER.getId())).isEqualTo(new SecondFactorDTO(false, null, null, 0));

        given(null);
        assertThat(useCase.find(USER.getId())).isEqualTo(new SecondFactorDTO(false, null, null, 0));
    }
}
