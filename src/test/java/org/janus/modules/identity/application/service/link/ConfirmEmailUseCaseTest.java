package org.janus.modules.identity.application.service.link;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ConfirmEmailUseCase")
class ConfirmEmailUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final EmailLink LINK =
            new EmailLink(UUID.randomUUID(), LinkPurpose.CONFIRM_EMAIL, "ana@janus.org");

    @Mock
    LinkRequests requests;

    @Mock
    EmailLinks links;

    @Mock
    ConfirmedEmails confirmedEmails;

    @InjectMocks
    ConfirmEmailUseCase useCase;

    @Captor
    ArgumentCaptor<Consumer<UserEntity>> send;

    private static UserEntity user(boolean verified) {
        return UserEntity.builder().id(LINK.userId()).email(LINK.email()).isEmailVerified(verified).build();
    }

    @Test
    @DisplayName("sends another link to who did not confirm the e-mail yet")
    void requests() {
        Result<Void> accepted = Result.accepted();
        when(requests.request(eq("ana@janus.org"), eq(CLIENT), any())).thenReturn(accepted);

        assertThat(useCase.request("ana@janus.org", CLIENT)).isSameAs(accepted);

        verify(requests).request(any(), any(), send.capture());
        send.getValue().accept(user(true));
        verifyNoInteractions(links);
        UserEntity unverified = user(false);
        send.getValue().accept(unverified);
        verify(links).sendConfirmation(unverified);
    }

    @Test
    @DisplayName("confirms the e-mail that the link went to")
    void completes() {
        when(links.open(LinkPurpose.CONFIRM_EMAIL, "token")).thenReturn(Result.ok(LINK));
        when(confirmedEmails.confirm(LINK)).thenReturn(Result.ok(user(true)));

        assertThat(useCase.complete("token")).returns(200, Result::getStatus);

        InOrder order = inOrder(links, confirmedEmails);
        order.verify(links).open(LinkPurpose.CONFIRM_EMAIL, "token");
        order.verify(confirmedEmails).confirm(LINK);
    }

    @Test
    @DisplayName("confirms nothing with a link that does not work anymore")
    void expiredLink() {
        when(links.open(LinkPurpose.CONFIRM_EMAIL, "token")).thenReturn(Result.badRequest("expired"));

        assertThat(useCase.complete("token").getError()).isEqualTo("expired");
        verifyNoInteractions(confirmedEmails);
    }
}
