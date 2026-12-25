package org.janus.modules.social.application.service.login;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.Arrival;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.modules.social.domain.visit.SocialVisit;
import org.janus.modules.social.port.in.login.IVisitProviderUseCase;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.modules.social.port.out.SocialVisitRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.domain.validations.Texts;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Sends people to a provider and takes them back, so that nobody else can come back in their place.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class VisitProviderUseCase implements IVisitProviderUseCase {

    private static final Duration PATIENCE = Duration.ofMinutes(10);
    private static final String PURPOSE = "social-visit";

    /**
     * What the providers say when the person did not want to. The standard has only the first one.
     */
    private static final Set<String> CANCELLED = Set.of("access_denied",
            "user_cancelled_login", "user_cancelled_authorize");

    private final SocialProviders providers;
    private final SocialVisitRepository visits;
    private final SecretCipherPort cipher;
    private final PublicAddress address;
    private final Clock clock;

    @Override
    public Result<URI> leave(String provider, Errand errand, String browser) {
        return find(provider).flatMap(found -> {
            ProviderRequest request = request(
                    found.id(), SecretTokens.generate(), SecretTokens.generate(), SecretTokens.generate());
            return ask(found, () -> found.loginAddress(request)).onSuccess(_ -> visits.insert(
                    SecretTokens.hash(request.state()),
                    new SocialVisit(found.id(), SecretTokens.hash(browser), request.nonce(),
                            cipher.encrypt(request.codeVerifier(), PURPOSE), errand),
                    OffsetDateTime.now(clock).plus(PATIENCE)));
        });
    }

    @Override
    public Result<Arrival> comeBack(String provider, ProviderAnswer answer, @Nullable String browser) {
        return find(provider).flatMap(found -> visitOf(found, answer.state(), browser)
                .map(visit -> Result.ok(new Arrival(visit.errand(), profileOf(found, answer, visit))))
                .orElseGet(() -> Result.<Arrival>badRequest("The login took too long, or began in another browser")
                        .withCode("invalid_social_login")));
    }

    private Optional<SocialVisit> visitOf(
            SocialProvider provider, @Nullable String state, @Nullable String browser) {
        if (state == null || browser == null) {
            return Optional.empty();
        }
        return visits.take(SecretTokens.hash(state), OffsetDateTime.now(clock))
                .filter(visit -> visit.provider().equals(provider.id()))
                .filter(visit -> visit.browserHash().equals(SecretTokens.hash(browser)));
    }

    private Result<SocialProfile> profileOf(SocialProvider provider, ProviderAnswer answer, SocialVisit visit) {
        if (answer.error() != null && CANCELLED.contains(answer.error())) {
            return Result.<SocialProfile>unauthorized("You did not let %s say who you are".formatted(provider.name()))
                    .withCode("login_cancelled");
        }
        return ask(provider, () -> {
            if (answer.code() == null) {
                throw new ProviderException(ProviderException.Kind.REFUSED, "It answered with an error", null);
            }
            ProviderRequest request = request(provider.id(),
                    answer.state(), visit.nonce(), cipher.decrypt(visit.codeVerifier(), PURPOSE));
            return provider.profileOf(answer, request);
        });
    }

    private ProviderRequest request(String provider, String state, String nonce, String codeVerifier) {
        return new ProviderRequest(
                state, nonce, codeVerifier, address.of("/login/with/%s/callback".formatted(provider)));
    }

    private static <T> Result<T> ask(SocialProvider provider, Supplier<T> question) {
        try {
            return Result.ok(question.get());
        } catch (ProviderException problem) {
            log.warn("Nobody can log in with {}: {}", provider.name(), Texts.forLog(problem.getMessage()),
                    problem.getCause());
            return switch (problem.getKind()) {
                case UNAVAILABLE -> Result.<T>failure(
                                "%s does not answer now. Try again later".formatted(provider.name()), 503)
                        .withCode("provider_unavailable");
                case REFUSED -> Result.<T>unauthorized("%s did not say who you are".formatted(provider.name()))
                        .withCode("provider_refused");
            };
        }
    }

    private Result<SocialProvider> find(String provider) {
        return providers.find(provider).map(Result::ok)
                .orElseGet(() -> Result.notFound("There is no login with this provider"));
    }
}
