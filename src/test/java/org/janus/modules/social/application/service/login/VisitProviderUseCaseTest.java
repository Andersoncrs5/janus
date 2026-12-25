package org.janus.modules.social.application.service.login;

import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.visit.Arrival;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.modules.social.domain.visit.SocialVisit;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.modules.social.port.out.SocialVisitRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.PublicAddress;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.TestClock;
import org.janus.support.TestKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.social.SocialSamples.errand;
import static org.janus.modules.social.SocialSamples.profile;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("VisitProviderUseCase")
class VisitProviderUseCaseTest {

    private static final String BROWSER = "the secret of the browser";
    private static final URI LOGIN_PAGE = URI.create("https://accounts.example.com/login");

    @Mock
    SocialProviders providers;

    @Mock
    SocialProvider google;

    @Mock
    SocialVisitRepository visits;

    @Spy
    SecretCipherPort cipher = new AesGcmSecretCipherAdapter(TestKeys.of('a'));

    @Spy
    PublicAddress address = PublicAddressSamples.address("https://id.example.org");

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    VisitProviderUseCase useCase;

    @Captor
    ArgumentCaptor<ProviderRequest> request;

    @Captor
    ArgumentCaptor<SocialVisit> visit;

    @BeforeEach
    void setUp() {
        lenient().when(providers.find("google")).thenReturn(Optional.of(google));
        lenient().when(google.id()).thenReturn("google");
        lenient().when(google.name()).thenReturn("Google");
    }

    @Test
    @DisplayName("sends the browser away with secrets that only this browser can bring back")
    void leaves() {
        when(google.loginAddress(any())).thenReturn(LOGIN_PAGE);

        assertThat(useCase.leave("google", errand(), BROWSER).getData()).isEqualTo(LOGIN_PAGE);

        verify(google).loginAddress(request.capture());
        ProviderRequest sent = request.getValue();
        assertThat(sent.callback()).isEqualTo("https://id.example.org/login/with/google/callback");
        OffsetDateTime end = clock.now().plusMinutes(10);
        verify(visits).insert(eq(SecretTokens.hash(sent.state())), visit.capture(), eq(end));
        assertThat(visit.getValue())
                .returns("google", SocialVisit::provider)
                .returns(SecretTokens.hash(BROWSER), SocialVisit::browserHash)
                .returns(sent.nonce(), SocialVisit::nonce)
                .returns(errand(), SocialVisit::errand);
        assertThat(visit.getValue().codeVerifier()).isNotEqualTo(sent.codeVerifier());
        assertThat(Set.of(sent.state(), sent.nonce(), sent.codeVerifier())).hasSize(3);
    }

    /**
     * @return the state of a browser that is away
     */
    private String away() {
        when(google.loginAddress(any())).thenReturn(LOGIN_PAGE);
        useCase.leave("google", errand(), BROWSER);
        verify(google).loginAddress(request.capture());
        verify(visits).insert(any(), visit.capture(), any());
        String state = request.getValue().state();
        when(visits.take(SecretTokens.hash(state), clock.now())).thenReturn(Optional.of(visit.getValue()));
        return state;
    }

    @Test
    @DisplayName("knows who comes back, and what they were about to do")
    void comesBack() {
        ProviderAnswer answer = new ProviderAnswer(away(), "code", null, null);
        when(google.profileOf(answer, request.getValue())).thenReturn(profile());

        Arrival arrival = useCase.comeBack("google", answer, BROWSER).getData();

        assertThat(arrival.errand()).isEqualTo(errand());
        assertThat(arrival.profile().getData()).isEqualTo(profile());
    }

    @Test
    @DisplayName("does not take an answer from another browser, which would put somebody into the account of another")
    void anotherBrowser() {
        ProviderAnswer answer = new ProviderAnswer(away(), "code", null, null);

        assertThat(useCase.comeBack("google", answer, "another secret"))
                .returns(400, Result::getStatus).returns("invalid_social_login", Result::getCode);

        verify(google, never()).profileOf(any(), any());
    }

    @Test
    @DisplayName("does not take the answer of one provider for the one of another")
    void anotherProvider() {
        ProviderAnswer answer = new ProviderAnswer(away(), "code", null, null);
        SocialProvider github = mock();
        when(github.id()).thenReturn("github");
        when(providers.find("github")).thenReturn(Optional.of(github));

        assertThat(useCase.comeBack("github", answer, BROWSER)).returns("invalid_social_login", Result::getCode);

        verify(github, never()).profileOf(any(), any());
    }

    static Stream<Arguments> incomplete() {
        return Stream.of(
                argumentSet("without a state", new ProviderAnswer(null, "code", null, null), BROWSER),
                argumentSet("that nobody waits for", new ProviderAnswer("state", "code", null, null), BROWSER),
                argumentSet("to a browser without a cookie", new ProviderAnswer("state", "code", null, null), null));
    }

    @ParameterizedTest
    @MethodSource("incomplete")
    @DisplayName("does not take an answer ")
    void incomplete(ProviderAnswer answer, String browser) {
        assertThat(useCase.comeBack("google", answer, browser)).returns("invalid_social_login", Result::getCode);
    }

    @ParameterizedTest
    @CsvSource({"access_denied, login_cancelled", "user_cancelled_login, login_cancelled",
            "user_cancelled_authorize, login_cancelled", "server_error, provider_refused", ", provider_refused"})
    @DisplayName("still knows where people were going when the provider did not let them in: ")
    void refused(String error, String code) {
        Arrival arrival = useCase.comeBack("google", new ProviderAnswer(away(), null, error, null), BROWSER).getData();

        assertThat(arrival.errand()).isEqualTo(errand());
        assertThat(arrival.profile()).returns(code, Result::getCode).returns(401, Result::getStatus);
        assertThat(arrival.profile().getError()).contains("Google");
    }

    @ParameterizedTest
    @CsvSource({"UNAVAILABLE, 503, provider_unavailable", "REFUSED, 401, provider_refused"})
    @DisplayName("says so when the provider does not answer, or not as it should: ")
    void problems(ProviderException.Kind kind, int status, String code) {
        ProviderAnswer answer = new ProviderAnswer(away(), "code", null, null);
        when(google.profileOf(any(), any())).thenThrow(new ProviderException(kind, "a detail for the log", null));

        assertThat(useCase.comeBack("google", answer, BROWSER).getData().profile())
                .returns(status, Result::getStatus).returns(code, Result::getCode)
                .satisfies(result -> assertThat(result.getError()).contains("Google").doesNotContain("detail"));
    }

    @Test
    @DisplayName("stays here when the provider is out before anybody leaves")
    void outBefore() {
        when(google.loginAddress(any()))
                .thenThrow(new ProviderException(ProviderException.Kind.UNAVAILABLE, "no answer", null));

        assertThat(useCase.leave("google", errand(), BROWSER)).returns(503, Result::getStatus);

        verifyNoInteractions(visits);
    }

    @Test
    @DisplayName("goes to no provider that is off")
    void unknown() {
        assertThat(useCase.leave("myspace", errand(), BROWSER)).returns(404, Result::getStatus);
        assertThat(useCase.comeBack("myspace", new ProviderAnswer("a", "b", null, null), BROWSER))
                .returns(404, Result::getStatus);
    }
}
