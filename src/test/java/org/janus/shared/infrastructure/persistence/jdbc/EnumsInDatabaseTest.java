package org.janus.shared.infrastructure.persistence.jdbc;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.audit.domain.chain.ChainEnd;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.mfa.domain.factor.MfaFactorType;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * The database refuses a value that no enum has, so it has to know the values of each one.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("The database")
class EnumsInDatabaseTest {

    private static final Pattern VALUE = Pattern.compile("'([^']+)'::");

    @Inject
    JdbcExecutor jdbc;

    static Stream<Arguments> constraints() {
        return Stream.of(
                arguments("ck_email_links_purpose", LinkPurpose.class),
                arguments("ck_login_challenges_first_factor", AuthenticationMethod.class),
                arguments("ck_sessions_authentication_methods", AuthenticationMethod.class),
                arguments("ck_oauth_grants_authentication_methods", AuthenticationMethod.class),
                arguments("ck_mfa_factors_type", MfaFactorType.class),
                arguments("ck_passkey_challenges_ceremony", Ceremony.class),
                arguments("ck_oauth_clients_type", ClientType.class),
                arguments("ck_oauth_clients_grant_types", GrantType.class),
                arguments("ck_inbox_status", InboxStatus.class),
                arguments("ck_cron_job_runs_status", RunStatus.class),
                arguments("ck_cron_job_runs_trigger", RunTrigger.class),
                arguments("ck_cron_job_runs_started_by_type", Actor.Type.class),
                arguments("ck_audit_logs_outcome", Outcome.class),
                arguments("ck_audit_logs_actor_type", Actor.Type.class),
                arguments("ck_request_records_actor_type", Actor.Type.class),
                arguments("ck_audit_chain_ends_name", ChainEnd.class));
    }

    static Stream<Arguments> types() {
        return Stream.of(
                arguments("permission_risk_level", PermissionRiskLevel.class),
                arguments("permission_effect", PermissionEffectEnum.class));
    }

    private static Set<String> valuesOf(Class<? extends EnumValue> type) {
        return Arrays.stream(type.getEnumConstants()).map(EnumValue::getValue).collect(Collectors.toSet());
    }

    @ParameterizedTest
    @MethodSource("constraints")
    @DisplayName("takes the values of the enum, and no other, in the constraint")
    void constraint(String name, Class<? extends EnumValue> type) {
        List<String> definitions = jdbc.list(new SqlStatement(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = ? AND conparentid = 0",
                List.of(name)), rs -> rs.getString(1));

        assertThat(definitions).singleElement().satisfies(definition ->
                assertThat(VALUE.matcher(definition).results().map((MatchResult value) -> value.group(1)))
                        .containsExactlyInAnyOrderElementsOf(valuesOf(type)));
    }

    @ParameterizedTest
    @MethodSource("types")
    @DisplayName("has the values of the enum in the same order in the type")
    void type(String name, Class<? extends EnumValue> type) {
        List<String> values = jdbc.list(new SqlStatement(
                "SELECT enumlabel FROM pg_enum WHERE enumtypid = CAST(? AS regtype) ORDER BY enumsortorder",
                List.of(name)), rs -> rs.getString(1));

        assertThat(values).containsExactlyElementsOf(
                Arrays.stream(type.getEnumConstants()).map(EnumValue::getValue).toList());
    }
}
