package org.janus.modules.sso.adapter.in.web;

import org.janus.shared.domain.result.Result;

final class Refusals {

    private Refusals() {
    }

    /**
     * @return why a form was refused, in one sentence that names the field
     */
    static String explain(Result<?> result) {
        return result.getFieldErrors().stream()
                .findFirst()
                .map(error -> "The " + error.field() + " " + error.message())
                .orElse(result.getError());
    }
}
