package org.janus.shared.infrastructure.persistence.housekeeping;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("Rows that are of no use anymore")
class HousekeepingTest extends BaseTest {

    private static final String USER = "(SELECT id FROM users LIMIT 1)";
    private static final Duration HALF_A_YEAR = Duration.ofDays(185);

    @Inject
    HousekeepingJob job;

    @Inject
    JdbcExecutor jdbc;

    static Stream<Arguments> tables() {
        return Stream.concat(whatEnds(), histories());
    }

    /**
     * What is of no use after its time.
     */
    private static Stream<Arguments> whatEnds() {
        return Stream.of(
                argumentSet("answers to repeated requests", "idempotency_keys", "idempotency_key", Duration.ZERO,
                        "caller, idempotency_key, fingerprint, expires_at", "'test', CAST(mark AS uuid), 'print', at"),
                argumentSet("wrong passwords", "throttles", "key", Duration.ZERO,
                        "key, attempts, blocked_until, forget_at", "mark, 1, at, at"),
                argumentSet("logins that wait for a code", "login_challenges", "token_hash", Duration.ZERO,
                        "user_id, token_hash, first_factor, expires_at, created_at",
                        USER + ", mark, 'pwd', at, before"),
                argumentSet("people who went to a provider", "social_visits", "state_hash", Duration.ZERO,
                        "state_hash, browser_hash, provider, nonce, code_verifier, destination, stays_logged_in,"
                                + " expires_at",
                        "mark, 'browser', 'google', 'nonce', 'verifier', '/account', false, at"),
                argumentSet("challenges for passkeys", "passkey_challenges", "challenge_hash", Duration.ZERO,
                        "ceremony, challenge_hash, expires_at, created_at", "'authentication', mark, at, before"),
                argumentSet("links that went by e-mail", "email_links", "token_hash", Duration.ZERO,
                        "user_id, purpose, email, token_hash, expires_at",
                        USER + ", 'confirm_email', 'ana@janus.org', mark, at"),
                argumentSet("e-mails that nobody could send", "emails", "content", Duration.ZERO,
                        "id, content, next_attempt_at, expires_at", "gen_random_uuid(), mark, at, at"),
                argumentSet("refresh tokens", "refresh_tokens", "token_hash", Duration.ZERO,
                        "session_id, user_id, token_hash, expires_at, created_at",
                        "(SELECT id FROM sessions LIMIT 1), " + USER + ", mark, at, before"),
                argumentSet("sessions of browsers", "browser_sessions", "token_hash", Duration.ofDays(30),
                        "session_id, user_id, token_hash, stays_logged_in, created_at",
                        "(SELECT id FROM sessions LIMIT 1), " + USER + ", mark, true, at"),
                argumentSet("codes of OAuth 2.0", "oauth_codes", "code_hash", Duration.ofDays(1),
                        "id, code_hash, oauth_client_id, session_id, redirect_uri, scopes, expires_at",
                        "gen_random_uuid(), mark, (SELECT id FROM oauth_clients LIMIT 1),"
                                + " (SELECT id FROM sessions LIMIT 1), 'https://shop.example.org', '{openid}', at"),
                argumentSet("logins of OAuth 2.0", "oauth_grants", "resource", Duration.ofDays(1),
                        "id, resource, oauth_client_id, user_id, scopes, authenticated_at, authentication_methods,"
                                + " last_used_at, expires_at",
                        "gen_random_uuid(), mark, (SELECT id FROM oauth_clients LIMIT 1), " + USER
                                + ", '{openid}', before, '{pwd}', before, at"),
                argumentSet("refresh tokens of applications", "oauth_refresh_tokens", "token_hash", Duration.ofDays(1),
                        "token_hash, oauth_grant_id, expires_at",
                        "mark, (SELECT id FROM oauth_grants LIMIT 1), at"),
                argumentSet("logouts that nobody could tell to applications", "oauth_logout_notices", "id",
                        Duration.ZERO, "id, oauth_client_id, user_id, next_attempt_at, expires_at",
                        "CAST(mark AS uuid), (SELECT id FROM oauth_clients LIMIT 1), gen_random_uuid(), at, at"));
    }

    private static Stream<Arguments> histories() {
        return Stream.of(
                argumentSet("sessions", "sessions", "user_agent", HALF_A_YEAR,
                        "user_id, user_agent, expires_at, created_at, authenticated_at, authentication_methods",
                        USER + ", mark, at, before, before, '{pwd}'"),
                argumentSet("API keys", "api_keys", "key_hash", HALF_A_YEAR,
                        "user_id, name, key_start, key_hash, permissions, expires_at, created_at",
                        USER + ", 'Payroll', 'janus_0123', mark, '{users:read}', at, before"),
                argumentSet("commands of other systems", "inbox", "message_id", Duration.ofDays(30),
                        "id, message_id, source, type, status, received_at",
                        "gen_random_uuid(), mark, 'shop', 'user.create', 'completed', at"),
                argumentSet("events that went to Kafka", "outbox", "subject", Duration.ofDays(30),
                        "id, topic, type, subject, data, status, occurred_at, settled_at",
                        "gen_random_uuid(), 'janus.user', 'user.created', mark, '{}', 'sent', before, at"),
                argumentSet("what could not be delivered", "dead_letters", "payload", Duration.ofDays(90),
                        "id, queue, type, payload, reason, created_at, died_at",
                        "gen_random_uuid(), 'events', 'user.created', mark, 'why', before, at"),
                argumentSet("runs of jobs", "cron_job_runs", "job", Duration.ofDays(90),
                        "id, job, trigger, instance, status, started_at, last_seen_at",
                        "gen_random_uuid(), mark, 'schedule', 'janus-0', 'succeeded', at, at"),
                argumentSet("requests", "request_records", "path", HALF_A_YEAR,
                        "actor_type, method, path, status, duration_ms, occurred_at",
                        "'anonymous', 'GET', mark, 200, 1, at"),
                argumentSet("login attempts", "login_attempts", "user_agent", HALF_A_YEAR,
                        "email_attempted, user_agent, success, failure_reason, created_at",
                        "'someone@example.org', mark, false, 'test', at"));
    }

    @ParameterizedTest
    @MethodSource("tables")
    @DisplayName("are deleted, and the others stay")
    void deletes(String table, String markColumn, Duration keepFor, String columns, String values) {
        loginMasterHTTP();
        register(OAuthClientSamples.webApp());
        OffsetDateTime limit = OffsetDateTime.now().minus(keepFor);
        String old = insert(table, columns, values, limit.minusMinutes(1));
        String recent = insert(table, columns, values, limit.plusMinutes(1));

        assertThat(job.run().isGood()).isTrue();

        assertThat(exists(table, markColumn, old)).isFalse();
        assertThat(exists(table, markColumn, recent)).isTrue();
    }

    private String insert(String table, String columns, String values, OffsetDateTime at) {
        String mark = UUID.randomUUID().toString();
        jdbc.execute(new SqlStatement("""
                INSERT INTO %s (%s) SELECT %s FROM (VALUES (?, CAST(? AS timestamptz), CAST(? AS timestamptz)))
                AS new (mark, at, before)""".formatted(table, columns, values), List.of(mark, at, at.minusDays(1))));
        return mark;
    }

    private boolean exists(String table, String column, String mark) {
        return jdbc.exists(new Select(table).and(column + "::text = ?", mark).toExists());
    }
}
