package org.janus.modules.reliability;

import org.janus.modules.reliability.domain.command.Command;

public final class CommandSamples {

    public static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";

    private CommandSamples() {
    }

    public static Command command(String type, String data) {
        return new Command("order-1", "https://shop.example.org", type, data);
    }

    /**
     * @return the message that an application sends
     */
    public static String message(String id, String type, String data) {
        return """
                {"specversion": "1.0", "id": "%s", "source": "https://shop.example.org", "type": "%s",
                 "time": "2030-01-01T10:00:00Z", "datacontenttype": "application/json", "data": %s}"""
                .formatted(id, type, data);
    }
}
