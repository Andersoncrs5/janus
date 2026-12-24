package org.janus.modules.authentication.application.service.token;

import io.quarkus.security.UnauthorizedException;
import io.smallrye.jwt.auth.principal.JWTParser;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.jwt.Claims;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.token.ITokenService;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.exception.InternalServerErrorException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.JwtProperties;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.NumericDate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class TokenService implements ITokenService {

    private final JWTParser parser;
    private final JwtProperties properties;
    private final JsonWebToken jwt;

    @Override
    public Result<String> generateToken(
            UserEntity user,
            List<String> roles,
            List<String> permissions
    ) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "User and ID are required to set the claims."
            );
        }

        if (Boolean.FALSE.equals(user.getIsActive())) {
            return Result.forbidden("User is unactive");
        }

        try {
            JwtClaims claims = createBaseClaims(user);

            Set<String> groups = new HashSet<>(
                    roles != null
                            ? roles
                            : Collections.emptyList()
            );

            groups.add("USER");

            claims.setClaim(
                    Claims.groups.name(),
                    groups
            );

            claims.setClaim(
                    "type",
                    "token"
            );

            claims.setClaim(
                    "permissions",
                    permissions != null
                            ? permissions
                            : Collections.emptyList()
            );

            claims.setExpirationTimeMinutesInTheFuture(
                    properties.exp().token() * 60
            );

            String token = signClaims(claims);

            return Result.ok(token);

        } catch (Exception e) {
            log.error("Could not sign the access token", e);
            throw new InternalServerErrorException(
                    e.getMessage(),
                    e
            );
        }
    }

    @Override
    public Result<Map<String, Object>> extractAllClaims(
            String token
    ) {
        JsonWebToken parsedToken = parseToken(token);

        Map<String, Object> claims = new HashMap<>();

        for (String name : parsedToken.getClaimNames()) {
            claims.put(
                    name,
                    parsedToken.getClaim(name)
            );
        }

        return Result.ok(claims);
    }

    @Override
    public Result<String> validateToken(String token) {
        return Result.ok(
                parseToken(token).getSubject()
        );
    }

    @Override
    public Result<TokenResponse> makeTokens(
            UserEntity user,
            List<String> roles,
            UserDTO userDTO
    ) {
        return null;
    }

    private JwtClaims createBaseClaims(UserEntity user) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "User and ID are required to set the claims."
            );
        }

        JwtClaims claims = new JwtClaims();

        claims.setSubject(
                user.getId().toString()
        );

        claims.setClaim(
                Claims.nickname.name(),
                user.getUsername()
        );

        claims.setClaim(
                Claims.email.name(),
                user.getEmail()
        );

        claims.setIssuedAt(
                NumericDate.fromSeconds(
                        System.currentTimeMillis() / 1000
                )
        );

        claims.setIssuer(
                "https://janus.api"
        );

        claims.setGeneratedJwtId();

        return claims;
    }

    private String signClaims(JwtClaims claims)
            throws Exception {

        PrivateKey privateKey = readPrivateKey();

        JsonWebSignature jws =
                new JsonWebSignature();

        jws.setPayload(
                claims.toJson()
        );

        jws.setKey(privateKey);

        jws.setHeader(
                "typ",
                "JWT"
        );

        jws.setAlgorithmHeaderValue(
                AlgorithmIdentifiers.RSA_USING_SHA256
        );

        return jws.getCompactSerialization();
    }

    private JsonWebToken parseToken(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException(
                    "Token missing"
            );
        }

        try {
            return parser.parse(token);
        } catch (Exception e) {
            throw new UnauthorizedException(
                    "Invalid token: " + e.getMessage()
            );
        }
    }

    private PrivateKey readPrivateKey()
            throws Exception {

        try (
                InputStream contentIS =
                        TokenService.class
                                .getResourceAsStream(
                                        "/privateKey.pem"
                                )
        ) {
            if (contentIS == null) {
                throw new RuntimeException(
                        "Private key not found: /privateKey.pem"
                );
            }

            byte[] tmp = contentIS.readAllBytes();

            String pem = new String(
                    tmp,
                    StandardCharsets.UTF_8
            )
                    .replaceAll(
                            "-----BEGIN (.*)-----",
                            ""
                    )
                    .replaceAll(
                            "-----END (.*)-----",
                            ""
                    )
                    .replace("\r\n", "")
                    .replace("\n", "")
                    .trim();

            byte[] encodedBytes =
                    Base64.getDecoder().decode(pem);

            PKCS8EncodedKeySpec keySpec =
                    new PKCS8EncodedKeySpec(
                            encodedBytes
                    );

            return KeyFactory
                    .getInstance("RSA")
                    .generatePrivate(keySpec);
        }
    }
}
