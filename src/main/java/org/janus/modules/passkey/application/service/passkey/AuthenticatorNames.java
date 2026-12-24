package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Map;
import java.util.UUID;

import static java.util.Map.entry;

/**
 * Names of who keeps the passkeys, by the model of the authenticator. They come from the list of the community
 * (github.com/passkeydeveloper/passkey-authenticator-aaguids).
 */
@ApplicationScoped
public class AuthenticatorNames {

    private static final Map<String, String> NAMES = Map.ofEntries(
            entry("ea9b8d66-4d01-1d21-3ce4-b6b48cb575d4", "Google Password Manager"),
            entry("fbfc3007-154e-4ecc-8c0b-6e020557d7bd", "Apple Passwords"),
            entry("dd4ec289-e01d-41c9-bb89-70fa845d4bf2", "iCloud Keychain"),
            entry("08987058-cadc-4b81-b6e1-30de50dcbe96", "Windows Hello"),
            entry("9ddd1817-af5a-4672-a2b9-3e3dd95000a9", "Windows Hello"),
            entry("6028b017-b1d4-4c02-b4b3-afcdafc96bb2", "Windows Hello"),
            entry("d3452668-01fd-4c12-926c-83a4204853aa", "Microsoft Password Manager"),
            entry("adce0002-35bc-c60a-648b-0b25f1f05503", "Chrome on Mac"),
            entry("771b48fd-d3d4-4f74-9232-fc157ab0507a", "Edge on Mac"),
            entry("53414d53-554e-4700-0000-000000000000", "Samsung Pass"),
            entry("bada5566-a7aa-401f-bd96-45619a55120d", "1Password"),
            entry("d548826e-79b4-db40-a3d8-11116f7e8349", "Bitwarden"),
            entry("531126d6-e717-415c-9320-3d9aa6981239", "Dashlane"),
            entry("b78a0a55-6ef8-d246-a042-ba0f6d55050c", "LastPass"),
            entry("b84e4048-15dc-4dd0-8640-f4f60813c8af", "NordPass"),
            entry("0ea242b4-43c4-4a1b-8b17-dd6d0b6baec6", "Keeper"),
            entry("50726f74-6f6e-5061-7373-50726f746f6e", "Proton Pass"),
            entry("fdb141b2-5d84-443e-8a35-4698c205a502", "KeePassXC"),
            entry("eaecdef2-1c31-5634-8639-f1cbd9c00a08", "KeePassDX"));

    public String nameOf(UUID aaguid) {
        return NAMES.getOrDefault(aaguid.toString(), "Passkey");
    }
}
