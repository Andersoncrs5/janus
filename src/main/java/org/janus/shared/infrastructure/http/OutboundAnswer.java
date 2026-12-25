package org.janus.shared.infrastructure.http;

public record OutboundAnswer(int status, String body) {

    public boolean isGood() {
        return status >= 200 && status < 300;
    }
}
