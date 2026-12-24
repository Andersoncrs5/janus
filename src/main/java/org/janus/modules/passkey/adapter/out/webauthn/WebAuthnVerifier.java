package org.janus.modules.passkey.adapter.out.webauthn;

import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.CollectedClientDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.AuthenticationRequest;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.RegistrationRequest;
import com.webauthn4j.data.attestation.authenticator.AAGUID;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.attestation.authenticator.COSEKey;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.util.Base64UrlUtil;
import com.webauthn4j.util.exception.WebAuthnException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RegistrationCredentialDTO;
import org.janus.modules.passkey.application.service.passkey.RelyingParty;
import org.janus.modules.passkey.domain.ceremony.PasskeyAlgorithm;
import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.out.PasskeyVerifier;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Slf4j
@ApplicationScoped
public class WebAuthnVerifier implements PasskeyVerifier {

    private static final List<PublicKeyCredentialParameters> ALGORITHMS = Arrays.stream(PasskeyAlgorithm.values())
            .map(algorithm -> new PublicKeyCredentialParameters(
                    PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.create(algorithm.getId())))
            .toList();

    private final ObjectConverter objects = new ObjectConverter();
    private final CollectedClientDataConverter clientData = new CollectedClientDataConverter(objects);

    /**
     * It does not ask who made the authenticator, because any one is good.
     */
    private final WebAuthnManager webAuthn = WebAuthnManager.createNonStrictWebAuthnManager(objects);
    private final String relyingPartyId;
    private final Set<Origin> origins;

    @Inject
    public WebAuthnVerifier(RelyingParty relyingParty) {
        this.relyingPartyId = relyingParty.getId();
        this.origins = relyingParty.getOrigins().stream().map(Origin::create).collect(Collectors.toSet());
    }

    @Override
    public Optional<String> challengeOf(String value) {
        return trusted(() -> encode(clientData.convert(value).getChallenge().getValue()));
    }

    @Override
    public Optional<PasskeyEntity> verifyRegistration(String challenge, RegistrationCredentialDTO.Response response) {
        return trusted(() -> {
            AuthenticatorData<?> authenticator = webAuthn.verify(
                    new RegistrationRequest(decode(response.attestationObject()), decode(response.clientDataJSON())),
                    new RegistrationParameters(expected(challenge), ALGORITHMS, true, true)
            ).getAttestationObject().getAuthenticatorData();
            AttestedCredentialData credential = authenticator.getAttestedCredentialData();
            return PasskeyEntity.builder()
                    .credentialId(encode(credential.getCredentialId()))
                    .publicKey(objects.getCborConverter().writeValueAsBytes(credential.getCOSEKey()))
                    .aaguid(credential.getAaguid().getValue())
                    .signCount(authenticator.getSignCount())
                    .transports(response.transports() == null ? Set.of() : response.transports())
                    .backupEligible(authenticator.isFlagBE())
                    .backedUp(authenticator.isFlagBS())
                    .build();
        });
    }

    @Override
    public Optional<PasskeyUse> verifyAuthentication(
            String challenge, PasskeyEntity passkey, AuthenticationCredentialDTO.Response response) {
        return trusted(() -> {
            byte[] credentialId = decode(passkey.getCredentialId());
            AuthenticatorData<?> authenticator = webAuthn.verify(
                    new AuthenticationRequest(
                            credentialId,
                            decode(response.authenticatorData()),
                            decode(response.clientDataJSON()),
                            decode(response.signature())),
                    new AuthenticationParameters(
                            expected(challenge), known(passkey, credentialId), List.of(credentialId), true, true)
            ).getAuthenticatorData();
            return new PasskeyUse(authenticator.getSignCount(), authenticator.isFlagBS());
        });
    }

    private ServerProperty expected(String challenge) {
        return ServerProperty.builder()
                .rpId(relyingPartyId)
                .origins(origins)
                .challenge(new DefaultChallenge(challenge))
                .build();
    }

    private CredentialRecord known(PasskeyEntity passkey, byte[] credentialId) {
        COSEKey key = objects.getCborConverter().readValue(passkey.getPublicKey(), COSEKey.class);
        return new CredentialRecordImpl(
                null,
                true,
                passkey.isBackupEligible(),
                passkey.isBackedUp(),
                passkey.getSignCount(),
                new AttestedCredentialData(new AAGUID(passkey.getAaguid()), credentialId, key),
                null,
                null,
                null,
                null);
    }

    private static <T> Optional<T> trusted(Supplier<T> verification) {
        try {
            return Optional.of(verification.get());
        } catch (WebAuthnException | IllegalArgumentException e) {
            log.warn("The answer of an authenticator was refused: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private static byte[] decode(String value) {
        return Base64UrlUtil.decode(value);
    }

    private static String encode(byte[] value) {
        return Base64UrlUtil.encodeToString(value);
    }
}
