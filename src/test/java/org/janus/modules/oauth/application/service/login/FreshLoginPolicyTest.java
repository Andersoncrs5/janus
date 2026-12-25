package org.janus.modules.oauth.application.service.login;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.oauth.AuthorizationRequestSamples;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.domain.security.SignaturePort;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FreshLoginPolicy")
class FreshLoginPolicyTest {

    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().build();

    @Mock
    SignaturePort signatures;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    FreshLoginPolicy policy;

    private static AuthorizationRequest.AuthorizationRequestBuilder request(String... prompts) {
        return AuthorizationRequestSamples.of(SHOP).prompts(Set.of(prompts));
    }

    private SessionEntity loggedIn(Duration ago) {
        return SessionEntity.builder()
                .authentication(new Authentication(clock.now().minus(ago), Set.of(AuthenticationMethod.PASSWORD)))
                .build();
    }

    /**
     * Signs like the real one: a text has one signature for each purpose.
     */
    private void signs() {
        lenient().when(signatures.sign(anyString(), anyString())).thenAnswer(call ->
                SecretTokens.hash(call.getArgument(1) + ":" + call.getArgument(0)));
        lenient().when(signatures.isRight(any(), anyString(), anyString())).thenAnswer(call ->
                SecretTokens.hash(call.getArgument(2) + ":" + call.getArgument(1)).equals(call.getArgument(0)));
    }

    @Test
    @DisplayName("takes any login when the application does not say")
    void anyLogin() {
        assertThat(policy.isFresh(request().build(), loggedIn(Duration.ofDays(20)))).isTrue();
        assertThat(policy.mark(request().build())).isNull();
        verifyNoInteractions(signatures);
    }

    @ParameterizedTest
    @CsvSource({"3600, PT59M, true", "3600, PT60M, true", "3600, PT61M, false", "0, PT1S, false",
            "999999999, P30D, true"})
    @DisplayName("takes a login that is not older than the application says")
    void maxAge(String maxAge, Duration ago, boolean fresh) {
        assertThat(policy.isFresh(request().maxAge(maxAge).build(), loggedIn(ago))).isEqualTo(fresh);
    }

    @Test
    @DisplayName("knows whether the user logged in because of the request")
    void isForRequest() {
        signs();
        AuthorizationRequest request = request().idTokenHint("token").build();
        SessionEntity before = loggedIn(Duration.ofSeconds(1));
        assertThat(policy.isFresh(request, before)).isTrue();
        assertThat(policy.isFor(request, before)).isFalse();

        AuthorizationRequest marked = request().idTokenHint("token").loginSince(policy.mark(request)).build();

        assertThat(policy.isFor(marked, before)).isFalse();
        assertThat(policy.isFor(marked, loggedIn(Duration.ZERO))).isTrue();
    }

    static Stream<AuthorizationRequest.AuthorizationRequestBuilder> demanding() {
        return Stream.of(request("login"), request("login", "consent"), request().maxAge("0"));
    }

    @ParameterizedTest
    @MethodSource("demanding")
    @DisplayName("takes the login that came after the request, and none from before it")
    void afterRequest(AuthorizationRequest.AuthorizationRequestBuilder request) {
        signs();
        SessionEntity before = loggedIn(Duration.ofSeconds(1));
        assertThat(policy.isFresh(request.build(), before)).isFalse();

        AuthorizationRequest marked = request.loginSince(policy.mark(request.build())).build();
        clock.advance(Duration.ofMinutes(5));

        assertThat(policy.isFresh(marked, before)).isFalse();
        assertThat(policy.isFresh(marked, loggedIn(Duration.ofMinutes(1)))).isTrue();
    }

    @Test
    @DisplayName("forgets a mark, so that an old page of the browser is worth nothing")
    void oldMark() {
        signs();
        AuthorizationRequest marked = request("login").loginSince(policy.mark(request("login").build())).build();

        clock.advance(Duration.ofMinutes(60));
        assertThat(policy.isFresh(marked, loggedIn(Duration.ofMinutes(50)))).isTrue();
        clock.advance(Duration.ofSeconds(1));

        assertThat(policy.isFresh(marked, loggedIn(Duration.ofMinutes(50)))).isFalse();
    }

    static Stream<Arguments> forged() {
        UnaryOperator<String> same = UnaryOperator.identity();
        return Stream.of(
                argumentSet("of another request", request("login").state("another"), same),
                argumentSet("of another application", request("login").clientId("another"), same),
                argumentSet("with another time", request("login"),
                        (UnaryOperator<String>) mark -> "0" + mark.substring(mark.indexOf('.'))),
                argumentSet("without a signature", request("login"),
                        (UnaryOperator<String>) mark -> mark.substring(0, mark.indexOf('.'))),
                argumentSet("that is no mark", request("login"), (UnaryOperator<String>) mark -> "yesterday.abc"));
    }

    @ParameterizedTest
    @MethodSource("forged")
    @DisplayName("does not take a mark")
    void forged(AuthorizationRequest.AuthorizationRequestBuilder request, UnaryOperator<String> change) {
        signs();
        String mark = policy.mark(request("login").build());

        AuthorizationRequest marked = request.loginSince(change.apply(mark)).build();

        assertThat(policy.isFresh(marked, loggedIn(Duration.ZERO))).isFalse();
    }
}
