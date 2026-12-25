package org.janus.modules.scim.domain.filter;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.AttributeType;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.modules.scim.domain.schema.Returned;
import org.janus.shared.domain.result.Result;

import java.util.Optional;
import java.util.function.Function;

/**
 * Reads the filters of RFC 7644, section 3.4.2.2, and the paths that say what to change, of section 3.5.2.
 */
public final class FilterParser {

    /**
     * Everybody who asks for more than this wants to make Janus busy.
     */
    private static final int MAX_DEPTH = 20;
    private static final int MAX_LENGTH = 4000;

    private final Tokens tokens;
    private final Function<String, Optional<AttributePath>> paths;
    private int depth;

    private FilterParser(Tokens tokens, Function<String, Optional<AttributePath>> paths) {
        this.tokens = tokens;
        this.paths = paths;
    }

    public static Result<Filter> parse(String text, ResourceSchema schema) {
        return read(text, "invalidFilter", tokens -> {
            FilterParser parser = new FilterParser(tokens, schema::path);
            return tokens.last(parser.either());
        });
    }

    /**
     * @return where to change something. Without an attribute, it is about something that Janus does not know
     */
    public static Result<Target> parsePath(String text, ResourceSchema schema) {
        return read(text, "invalidPath", tokens -> tokens.last(target(tokens, schema)));
    }

    private static <T> Result<T> read(String text, String problem, Function<Tokens, T> reader) {
        if (text.length() > MAX_LENGTH) {
            return Result.<T>badRequest("It is longer than " + MAX_LENGTH + " characters").withCode(problem);
        }
        try {
            return Result.ok(reader.apply(Tokens.of(text)));
        } catch (NotAFilterException e) {
            return Result.<T>badRequest(e.getMessage()).withCode(problem);
        }
    }

    private static Target target(Tokens tokens, ResourceSchema schema) {
        String name = tokens.word("an attribute");
        AttributePath path = schema.path(name).orElse(null);
        if (!tokens.skip("[")) {
            return new Target(path, null);
        }
        if (path == null || path.part() != null || !path.attribute().isComplex()) {
            // What is between the brackets has names that nobody here knows
            tokens.skipAll();
            return Target.UNKNOWN;
        }
        Filter filter = parts(tokens, path.attribute(), 0).either();
        tokens.expect("]");
        if (!tokens.hasNext()) {
            return new Target(path, filter);
        }
        String part = tokens.word("a part of the attribute");
        return !part.startsWith(".")
                ? tokens.fail("a part of the attribute")
                : path.attribute().part(part.substring(1))
                        .map(found -> new Target(new AttributePath(path.attribute(), found), filter))
                        .orElse(Target.UNKNOWN);
    }

    /**
     * @return who reads what is between the brackets, where the names are those of the parts
     */
    private static FilterParser parts(Tokens tokens, Attribute attribute, int depth) {
        FilterParser parser = new FilterParser(tokens,
                name -> attribute.part(name).map(part -> new AttributePath(part, null)));
        parser.depth = depth;
        return parser;
    }

    private Filter either() {
        if (++depth > MAX_DEPTH) {
            throw new NotAFilterException("It has too many parentheses");
        }
        Filter filter = both();
        while (tokens.skipWord("or")) {
            filter = new Filter.Or(filter, both());
        }
        depth--;
        return filter;
    }

    private Filter both() {
        Filter filter = one();
        while (tokens.skipWord("and")) {
            filter = new Filter.And(filter, one());
        }
        return filter;
    }

    private Filter one() {
        if (tokens.skip("(")) {
            Filter filter = either();
            tokens.expect(")");
            return filter;
        }
        String name = tokens.word("an attribute");
        if (name.equalsIgnoreCase("not") && tokens.skip("(")) {
            Filter filter = either();
            tokens.expect(")");
            return new Filter.Not(filter);
        }
        AttributePath path = paths.apply(name)
                .orElseThrow(() -> new NotAFilterException("There is no attribute '" + name + "' to look for"));
        return tokens.skip("[") ? values(path) : condition(path);
    }

    private Filter values(AttributePath path) {
        if (path.part() != null || !path.attribute().isComplex()) {
            throw new NotAFilterException("'" + path.name() + "' has no parts to look into");
        }
        Filter filter = parts(tokens, path.attribute(), depth).either();
        tokens.expect("]");
        return new Filter.Any(path.attribute(), filter);
    }

    private Filter condition(AttributePath path) {
        if (path.target().returned() == Returned.NEVER) {
            throw new NotAFilterException("Nobody can look for '" + path.name() + "'");
        }
        if (tokens.skipWord("pr")) {
            return new Filter.Present(path);
        }
        String word = tokens.word("an operator");
        Operator operator = Operator.of(word)
                .orElseThrow(() -> new NotAFilterException("'" + word + "' is not an operator"));
        AttributePath value = path.toValue().orElseThrow(() -> new NotAFilterException(
                "'" + path.name() + "' has several parts. Say which one, as in " + path.name() + "."
                + path.target().parts().getFirst().name()));
        return compare(value, operator, tokens.value());
    }

    private static Filter compare(AttributePath path, Operator operator, @Nullable Object value) {
        if (value == null) {
            return switch (operator) {
                case EQUAL -> new Filter.Not(new Filter.Present(path));
                case NOT_EQUAL -> new Filter.Present(path);
                default -> throw new NotAFilterException("null has no order and no letters");
            };
        }
        AttributeType type = path.target().type();
        if (type == AttributeType.BOOLEAN && (operator.needsText() || operator.needsOrder())
                || type == AttributeType.DATE_TIME && operator.needsText()) {
            throw new NotAFilterException("'" + operator.getValue() + "' makes no sense for '" + path.name() + "'");
        }
        return new Filter.Comparison(path, operator, Values.read(type, value).orElseThrow(
                () -> new NotAFilterException("'" + value + "' is not a value of '" + path.name() + "'")));
    }
}
