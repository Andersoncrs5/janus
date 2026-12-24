package org.janus.modules.authentication.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.session.IIssueTokensUseCase;

import java.time.OffsetDateTime;

/**
 * Either the tokens of the session or what is missing. Who has a second factor gets the token that goes on with the
 * login.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginResponse(
        Status status,
        @JsonUnwrapped
        TokenResponse tokens,
        String mfaToken,
        OffsetDateTime expMfaToken
) {
    public enum Status {
        AUTHENTICATED,
        MFA_REQUIRED,
        EMAIL_NOT_VERIFIED
    }

    static LoginResponse authenticated(TokenResponse tokens) {
        return new LoginResponse(Status.AUTHENTICATED, tokens, null, null);
    }

    /**
     * @param issueTokens gives the tokens of a session that was just opened
     */
    static LoginResponse of(LoginOutcome outcome, IIssueTokensUseCase issueTokens) {
        return switch (outcome) {
            case LoginOutcome.Authenticated(OpenedSession opened) -> authenticated(issueTokens.execute(opened));
            case LoginOutcome.SecondFactorRequired(String token, OffsetDateTime expiresAt) ->
                    new LoginResponse(Status.MFA_REQUIRED, null, token, expiresAt);
            case LoginOutcome.EmailNotVerified() -> new LoginResponse(Status.EMAIL_NOT_VERIFIED, null, null, null);
        };
    }
}
