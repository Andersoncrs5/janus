package org.janus.shared.infrastructure.web;

import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.janus.shared.domain.database.ConstraintErrors;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.exception.ImpossibleTextException;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.domain.filter.FilterParameters;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.StrictJson;
import org.janus.shared.infrastructure.security.access.RefusedCredential;
import org.janus.shared.infrastructure.security.access.StepUpRequiredException;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Answers every exception as problem+json. Details of unexpected errors go to the log only.
 */
public class GlobalExceptionHandler {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionHandler.class);
    private static final String BUSY = "Janus cannot do this right now. Try again in a moment";
    private static final Duration COME_BACK = Duration.ofSeconds(5);
    private static final Set<ElementKind> MEANINGLESS =
            Set.of(ElementKind.METHOD, ElementKind.PARAMETER, ElementKind.CONTAINER_ELEMENT);

    @ServerExceptionMapper
    public Response unauthorized(UnauthorizedException ex) {
        return Responses.problem(401, "Authentication is required");
    }

    @ServerExceptionMapper
    public Response authenticationFailed(AuthenticationFailedException ex) {
        LOG.debug("Rejected credentials", ex);
        return RefusedCredential.reasonOf(ex)
                .map(Responses::problem)
                .orElseGet(() -> Responses.problem(401, "The credentials are not valid"));
    }

    @ServerExceptionMapper
    public Response forbidden(ForbiddenException ex) {
        return Responses.problem(403, Objects.requireNonNullElse(ex.getMessage(), "You may not do this"));
    }

    @ServerExceptionMapper
    public Response stepUpRequired(StepUpRequiredException ex) {
        return Responses.stepUp(ex.getCode(), ex.getMessage(), ex.getRequirement());
    }

    @ServerExceptionMapper
    public Response invalidValue(MismatchedInputException ex) {
        List<FieldError> errors = StrictJson.errorsOf(ex);
        return errors.isEmpty()
                ? Responses.problem(400, "The request body does not have the expected format")
                : Responses.problem(Result.invalid("The request body has an invalid value", errors));
    }

    @ServerExceptionMapper
    public Response invalidInput(ConstraintViolationException ex) {
        List<FieldError> errors = ex.getConstraintViolations().stream()
                .map(violation ->
                        new FieldError(fieldOf(violation), violation.getMessage()))
                .sorted(Comparator.comparing(FieldError::field))
                .toList();
        return Responses.problem(Result.invalid("The request has invalid fields", errors));
    }

    @ServerExceptionMapper
    public Response unavailable(UnavailableException ex) {
        LOG.error("Something that a request needs does not work right now", ex);
        return Response.fromResponse(Responses.problem(503, BUSY))
                .header(HttpHeaders.RETRY_AFTER, COME_BACK.toSeconds())
                .build();
    }

    @ServerExceptionMapper
    public Response lostUpdate(OptimisticLockException ex) {
        return Responses.problem(409, "Someone else changed this record. Load it again and retry");
    }

    @ServerExceptionMapper
    public Response violatedConstraint(DataIntegrityViolationException ex) {
        LOG.warn("A database constraint nobody mapped was violated", ex);
        return Responses.problem(ConstraintErrors.explain(ex));
    }

    /**
     * Nobody types such a character, so there is nothing to learn from it for the log.
     */
    @ServerExceptionMapper
    public Response impossibleText(ImpossibleTextException ex) {
        LOG.debug("A request had an impossible text", ex);
        return Responses.problem(400, "The request has a character that no text has");
    }

    /**
     * A value that cannot be read counts as something that does not exist, wherever it is. That is right for a path,
     * but an endpoint without parameters in its path does exist, so the wrong value is in the query.
     */
    @ServerExceptionMapper
    public Response notFound(NotFoundException ex, UriInfo uri) {
        return ex.getCause() != null && uri.getPathParameters().isEmpty()
                ? Responses.problem(400, "A parameter of the query has an invalid value")
                : http(ex);
    }

    @ServerExceptionMapper
    public Response http(WebApplicationException ex) {
        int status = ex.getResponse().getStatus();
        if (status >= 500) {
            return unexpected(ex);
        }
        Response problem = Responses.problem(status, describe(status, ex));
        Object allowed = ex.getResponse().getHeaders().getFirst(HttpHeaders.ALLOW);
        return allowed == null ? problem : Response.fromResponse(problem).header(HttpHeaders.ALLOW, allowed).build();
    }

    @ServerExceptionMapper
    public Response unexpected(Throwable ex) {
        LOG.error("Unexpected error", ex);
        return Responses.problem(500, "An unexpected error occurred");
    }

    /**
     * The path starts with the method and the parameter of the controller, and says that an item of a list is one. None
     * of them means anything to the client. The place of the item in the list stays, when there is one.
     */
    private static String fieldOf(ConstraintViolation<?> violation) {
        String field = StreamSupport.stream(violation.getPropertyPath().spliterator(), false)
                .filter(node -> !MEANINGLESS.contains(node.getKind()))
                .map(node -> node.toString().replace("[]", ""))
                .map(name -> nameInQuery(violation.getLeafBean(), name))
                .collect(Collectors.joining("."));
        return field.isEmpty() ? "body" : field;
    }

    /**
     * A parameter has not always the name of its field, such as {@code version_min}.
     */
    private static String nameInQuery(@Nullable Object bean, String field) {
        return bean == null ? field : FilterParameters.of(bean.getClass()).nameOf(field).orElse(field);
    }

    private static String describe(int status, WebApplicationException ex) {
        return switch (status) {
            case 400 -> ex.getCause() instanceof com.fasterxml.jackson.core.JsonProcessingException
                    ? "The request body is not valid JSON"
                    : "The request is invalid";
            case 404 -> "The resource does not exist";
            case 405 -> "The method is not allowed for this resource";
            case 406 -> "None of the accepted media types can be produced";
            case 413 -> "The request body is too large";
            case 415 -> "The media type of the body is not supported";
            default -> "The request could not be processed";
        };
    }
}
