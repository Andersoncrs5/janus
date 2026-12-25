package org.janus.modules.audit.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
@Tag("integration")
@DisplayName("The export of the audit log")
class AuditExportTest extends BaseTest {

    @Inject
    IChainAuditRecordsUseCase chainRecords;

    @Inject
    AuditLogRepository auditLog;

    private TokenResponse operator;
    private UUID user;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("audit:export");
        user = createUserHTTP().user().getId();
        boolean othersWait;
        do {
            othersWait = chainRecords.execute();
        } while (othersWait);
    }

    private ValidatableResponse export(Map<String, ?> query) {
        return given()
                .header("Authorization", "Bearer " + operator.token())
                .queryParams(query)
                .when().get("/v1/audit-log/export").then();
    }

    @Test
    @DisplayName("has one line of JSON for each record, the oldest first, which everybody can check")
    void ndjson() {
        String text = export(Map.of("subject", user)).statusCode(200)
                .contentType("application/x-ndjson")
                .header("Content-Disposition", "attachment; filename=\"audit-log.ndjson\"")
                .extract().asString();

        assertThat(text).endsWith("\n");
        List<JsonPath> records = text.lines().map(JsonPath::new).toList();
        assertThat(records).extracting(record -> record.getString("event"))
                .containsExactly("user.created", "user-role.created", "device.registered", "session.started");
        assertThat(records).extracting(record -> record.getString("data.userId")).containsOnly(user.toString());
        assertThat(text.lines()).allSatisfy(line -> {
            int hash = line.lastIndexOf(",\"hash\":");
            assertThat(new JsonPath(line).getString("hash"))
                    .isEqualTo(SecretTokens.hash(line.substring(0, hash) + "}"));
        });
    }

    @Test
    @DisplayName("opens in a spreadsheet")
    void csv() {
        String text = export(Map.of("subject", user, "event", "user.created", "format", "csv")).statusCode(200)
                .contentType(startsWith("text/csv"))
                .header("Content-Disposition", "attachment; filename=\"audit-log.csv\"")
                .extract().asString();

        assertThat(text.lines()).hasSize(2);
        assertThat(text.lines()).first().isEqualTo("position,occurredAt,event,outcome,actorType,actorId,credentialId,"
                + "actingAs,subject,ipAddress,userAgent,traceId,data");
        assertThat(text.lines()).last().asString()
                .contains(",user.created,SUCCESS,ANONYMOUS,,,," + user + ",127.0.0.1,")
                .endsWith(",\"{\"\"userId\"\":\"\"" + user + "\"\"}\"");
    }

    @Test
    @DisplayName("is recorded too, and is not for everybody who reads the log")
    void recorded() {
        export(Map.of("subject", user)).statusCode(200);

        AuditFilter exports = AuditFilter.builder()
                .event("audit-log.exported").actorId(operator.user().getId()).build();
        assertThat(auditLog.find(exports, null, 10)).hasSize(1);
        operator = createOperatorHTTP("audit:read");
        export(Map.of()).statusCode(403);
    }

    @Test
    @DisplayName("has no other formats")
    void unknownFormat() {
        export(Map.of("format", "pdf")).statusCode(400);
    }
}
