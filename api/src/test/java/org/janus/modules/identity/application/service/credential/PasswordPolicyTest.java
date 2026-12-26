package org.janus.modules.identity.application.service.credential;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.PasswordProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("PasswordPolicy")
class PasswordPolicyTest {

    private static final UserEntity MARIA = UserEntity.builder()
            .email("maria.silva@example.com")
            .username("mariazinha")
            .fullName("Maria Aparecida da Silva")
            .build();
    private static final UserEntity NOBODY = UserEntity.builder().email("x@y.zz").build();

    private static PasswordPolicy policy(Map<String, String> configuration) {
        return new PasswordPolicy(ConfigMappings.of(PasswordProperties.class, configuration));
    }

    private static String messageFor(String password, UserEntity user) {
        Result<Void> result = policy(Map.of()).check(password, user);

        assertThat(result)
                .returns(400, Result::getStatus)
                .returns("weak_password", Result::getCode)
                .returns("Choose another password", Result::getError);
        assertThat(result.getFieldErrors()).singleElement().returns("password", FieldError::field);
        return result.getFieldErrors().getFirst().message();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "correct horse battery staple",
            "minha frase bem comprida",
            "Kx9#mP2$vL5n",
            "senha com çãõé e 🔑",
    })
    @DisplayName("accepts what is hard to guess, whatever the characters are")
    void strong(String password) {
        assertThat(policy(Map.of()).check(password, MARIA).isSuccess()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"password1234", "P@ssw0rd1234", "aaaaaaaaaaaa", "123456789012", "qwertyuiop12"})
    @DisplayName("refuses what everybody tries first")
    void common(String password) {
        assertThat(messageFor(password, NOBODY)).startsWith("is easy to guess. ");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "maria.silva@example.com",
            "Maria.Silva2024",
            "mariazinha12",
            "aparecida.silva",
            "MARIAaparecidaDAsilva",
            "janus.maria.2024",
    })
    @DisplayName("refuses what is little more than a name of the user")
    void personal(String password) {
        assertThat(messageFor(password, MARIA))
                .startsWith("is easy to guess. Your name and your e-mail do not count. ");
    }

    @Test
    @DisplayName("lets a good password have a name of the user in it")
    void nameInside() {
        assertThat(policy(Map.of()).check("maria likes sour green apples", MARIA).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("counts characters, not the space they take")
    void length() {
        assertThat(messageFor("Kx9#mP2$vL5", NOBODY)).isEqualTo("must have at least 12 characters");
        assertThat(messageFor("🔑🔒🗝🔓🔐", NOBODY)).isEqualTo("must have at least 12 characters");
        assertThat(messageFor("Kx9#mP2$vL5n".repeat(11), NOBODY)).isEqualTo("must have at most 128 characters");
    }

    @Test
    @DisplayName("explains itself in the language of the other messages")
    void language() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.JAPAN);
            assertThat(messageFor("password1234", NOBODY)).isEqualTo("is easy to guess. "
                    + "This is a very common password. Add another word or two. Uncommon words are better.");
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    @DisplayName("follows the configuration")
    void configuration() {
        PasswordPolicy lenient = policy(Map.of(
                "janus.security.password.min-length", "8",
                "janus.security.password.min-strength", "0"));

        assertThat(lenient.check("password", NOBODY).isSuccess()).isTrue();
        assertThat(lenient.check("passwor", NOBODY).getFieldErrors().getFirst().message())
                .isEqualTo("must have at least 8 characters");
    }
}
