package org.janus.modules.audit.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.audit.application.dto.record.AuditFilterDTO;
import org.janus.modules.audit.application.dto.record.AuditIntegrityDTO;
import org.janus.modules.audit.application.dto.record.AuditRecordDTO;
import org.janus.modules.audit.application.dto.record.OwnActivityDTO;
import org.janus.modules.audit.application.service.record.AuditStories;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.modules.audit.port.in.record.IExportAuditRecordsUseCase;
import org.janus.modules.audit.port.in.record.IFindAuditRecordsUseCase;
import org.janus.shared.domain.base.FilterBaseDTO;
import org.janus.shared.domain.page.Slice;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.jboss.resteasy.reactive.RestResponse;

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.stream.Stream;

@Tag(name = "Audit log")
@Path("/v1/audit-log")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class AuditLogController {

    private final IFindAuditRecordsUseCase findRecords;
    private final ICheckAuditLogUseCase checkLog;
    private final IExportAuditRecordsUseCase exportRecords;
    private final AuditStories stories;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("audit:read")
    @Operation(summary = "Search what happened")
    @APIResponse(responseCode = "200", description = "The records, the newest first")
    public RestResponse<Slice<AuditRecordDTO>> find(
            @BeanParam AuditFilterDTO filter,
            @QueryParam("before") Long before,
            @QueryParam("size") @DefaultValue("20") @Min(1) @Max(FilterBaseDTO.MAX_SIZE) int size
    ) {
        return RestResponse.ok(findRecords.execute(filter.toFilter(), before, size)
                .map(record -> AuditRecordDTO.of(record, stories.tell(record))));
    }

    /**
     * What the user did, and what happened to the user.
     */
    @GET
    @Path("/me")
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "List what happened to your account")
    @APIResponse(responseCode = "200", description = "The records, the newest first")
    public RestResponse<Slice<OwnActivityDTO>> findMine(
            @QueryParam("event") String event,
            @QueryParam("before") Long before,
            @QueryParam("size") @DefaultValue("20") @Min(1) @Max(FilterBaseDTO.MAX_SIZE) int size
    ) {
        UUID me = currentUser.id();
        AuditFilter mine = AuditFilter.builder().involving(me).event(event).build();
        return RestResponse.ok(findRecords.execute(mine, before, size)
                .map(record -> OwnActivityDTO.of(record, me)));
    }

    /**
     * Reads the whole log, so it may take a while.
     */
    @GET
    @Path("/integrity")
    @RunOnVirtualThread
    @RequiresPermission("audit:read")
    @Operation(summary = "Check that nobody changed the log",
            description = "Reads the whole log, so it may take a while.")
    @APIResponse(responseCode = "200", description = "What was found")
    public RestResponse<AuditIntegrityDTO> check() {
        return RestResponse.ok(AuditIntegrityDTO.of(checkLog.execute()));
    }

    /**
     * Leaves out the records of the last moments, which have no place in the chain yet.
     */
    @GET
    @Path("/export")
    @Produces({"application/x-ndjson", "text/csv"})
    @RunOnVirtualThread
    @RequiresPermission("audit:export")
    @Operation(summary = "Download the log",
            description = "Leaves out the records of the last moments, which have no place in the chain yet.")
    @APIResponse(responseCode = "200", description = "The file, one record in each line", content = {
            @Content(mediaType = "application/x-ndjson", schema = @Schema(ref = "ChainedAuditRecord")),
            @Content(mediaType = "text/csv", schema = @Schema(type = SchemaType.STRING)),
    })
    public Response export(
            @BeanParam AuditFilterDTO filter,
            @QueryParam("format") @DefaultValue("ndjson") AuditExportFormat format
    ) {
        Stream<ChainedRecord> records = exportRecords.execute(filter.toFilter(), currentUser.caller());
        StreamingOutput content = output -> {
            Writer writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
            writer.write(format.getHeader());
            for (ChainedRecord record : (Iterable<ChainedRecord>) records::iterator) {
                writer.write(format.line(record));
            }
            writer.flush();
        };
        return Response.ok(content, format.getMediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + format.fileName() + "\"")
                .build();
    }
}
