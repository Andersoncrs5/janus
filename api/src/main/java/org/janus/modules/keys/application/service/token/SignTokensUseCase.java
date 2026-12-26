package org.janus.modules.keys.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.keys.application.service.key.KeyRing;
import org.janus.modules.keys.domain.key.SigningKey;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.NumericDate;
import org.jose4j.jwt.consumer.InvalidJwtException;
import org.jose4j.jwt.consumer.JwtConsumer;
import org.jose4j.jwt.consumer.JwtConsumerBuilder;
import org.jose4j.jwx.HeaderParameterNames;
import org.jose4j.jwx.JsonWebStructure;
import org.jose4j.lang.JoseException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class SignTokensUseCase implements ISignTokensUseCase {

    private static final String ALGORITHM = AlgorithmIdentifiers.RSA_USING_SHA256;

    private final KeyRing keyRing;
    private final TokenProperties properties;
    private final Clock clock;

    @Override
    public SignedToken sign(TokenType type, Map<String, Object> claims, Duration lifetime) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(lifetime);
        String id = UUID.randomUUID().toString();
        JwtClaims jwt = new JwtClaims();
        claims.forEach(jwt::setClaim);
        jwt.setIssuer(properties.issuer());
        jwt.setIssuedAt(NumericDate.fromSeconds(now.getEpochSecond()));
        jwt.setNotBefore(NumericDate.fromSeconds(now.getEpochSecond()));
        jwt.setExpirationTime(NumericDate.fromSeconds(expiresAt.getEpochSecond()));
        jwt.setJwtId(id);
        return new SignedToken(sign(type, jwt), id, expiresAt.atOffset(ZoneOffset.UTC));
    }

    private String sign(TokenType type, JwtClaims claims) {
        SigningKey key = keyRing.current();
        JsonWebSignature jws = new JsonWebSignature();
        jws.setAlgorithmHeaderValue(ALGORITHM);
        jws.setKeyIdHeaderValue(key.kid());
        jws.setHeader(HeaderParameterNames.TYPE, type.getHeader());
        jws.setPayload(claims.toJson());
        jws.setKey(key.privateKey());
        try {
            return jws.getCompactSerialization();
        } catch (JoseException e) {
            throw new IllegalStateException("The token could not be signed", e);
        }
    }

    @Override
    public Optional<Map<String, Object>> verify(TokenType type, String audience, String token) {
        return claimsOf(type, token, checks -> checks.setExpectedAudience(true, audience));
    }

    @Override
    public Optional<Map<String, Object>> read(TokenType type, String token) {
        return claimsOf(type, token, JwtConsumerBuilder::setSkipDefaultAudienceValidation);
    }

    @Override
    public Optional<Map<String, Object>> recognize(TokenType type, String token) {
        return keyIdOf(token).flatMap(keyRing::findOfAnyAge).flatMap(key -> claimsOf(type, token, key, checks -> checks
                .setSkipDefaultAudienceValidation()
                .setAllowedClockSkewInSeconds(Integer.MAX_VALUE)));
    }

    private Optional<Map<String, Object>> claimsOf(
            TokenType type, String token, UnaryOperator<JwtConsumerBuilder> checks) {
        return keyIdOf(token).flatMap(keyRing::find).flatMap(key -> claimsOf(type, token, key, checks));
    }

    private Optional<Map<String, Object>> claimsOf(
            TokenType type, String token, SigningKey key, UnaryOperator<JwtConsumerBuilder> checks) {
        JwtConsumer consumer = checks.apply(new JwtConsumerBuilder()
                .setVerificationKey(key.publicKey())
                .setJwsAlgorithmConstraints(AlgorithmConstraints.ConstraintType.PERMIT, ALGORITHM)
                .setExpectedType(true, type.getHeader())
                .setExpectedIssuer(true, properties.issuer())
                .setRequireSubject()
                .setRequireExpirationTime()
                .setAllowedClockSkewInSeconds((int) properties.clockSkew().toSeconds())
                .setEvaluationTime(NumericDate.fromMilliseconds(clock.millis())))
                .build();
        try {
            return Optional.of(consumer.processToClaims(token).getClaimsMap());
        } catch (InvalidJwtException e) {
            log.debug("Token refused: {}", e.getErrorDetails());
            return Optional.empty();
        }
    }

    private static Optional<String> keyIdOf(String token) {
        try {
            return Optional.ofNullable(JsonWebStructure.fromCompactSerialization(token).getKeyIdHeaderValue());
        } catch (JoseException e) {
            return Optional.empty();
        }
    }
}
