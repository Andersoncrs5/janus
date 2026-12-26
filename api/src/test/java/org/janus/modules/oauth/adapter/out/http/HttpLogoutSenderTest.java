package org.janus.modules.oauth.adapter.out.http;

import org.janus.shared.infrastructure.http.OutboundHttp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.BodySubscribers;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("HttpLogoutSender")
class HttpLogoutSenderTest {

    private static final String URL = "https://shop.example.com/logged-out";

    @Mock
    OutboundHttp http;

    @InjectMocks
    HttpLogoutSender sender;

    @Captor
    ArgumentCaptor<HttpRequest> request;

    @Test
    @DisplayName("sends the token in a form")
    void sends() throws IOException {
        when(http.tell(any(), any())).thenReturn(200);

        assertThat(sender.send(URL, "ey.J+/=")).isEmpty();

        verify(http).tell(eq("application"), request.capture());
        assertThat(request.getValue())
                .returns("POST", HttpRequest::method)
                .returns(URI.create(URL), HttpRequest::uri)
                .returns(Optional.of("application/x-www-form-urlencoded"),
                        sent -> sent.headers().firstValue("Content-Type"));
        assertThat(bodyOf(request.getValue())).isEqualTo("logout_token=ey.J%2B%2F%3D");
    }

    private static String bodyOf(HttpRequest request) {
        BodySubscriber<String> body = BodySubscribers.ofString(StandardCharsets.UTF_8);
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<>() {
            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                body.onSubscribe(subscription);
            }

            @Override
            public void onNext(ByteBuffer item) {
                body.onNext(List.of(item));
            }

            @Override
            public void onError(Throwable problem) {
                body.onError(problem);
            }

            @Override
            public void onComplete() {
                body.onComplete();
            }
        });
        return body.getBody().toCompletableFuture().join();
    }

    @ParameterizedTest
    @CsvSource({"200, true", "204, true", "307, false", "400, false", "404, false", "503, false"})
    @DisplayName("believes only an application that says that it took the token")
    void answers(int status, boolean taken) throws IOException {
        when(http.tell(any(), any())).thenReturn(status);

        assertThat(sender.send(URL, "token")).isEqualTo(taken ? Optional.empty() : Optional.of("HTTP " + status));
    }

    @Test
    @DisplayName("tells when nobody is there")
    void silence() throws IOException {
        when(http.tell(any(), any())).thenThrow(new IOException("shop.example.com did not answer in 10 seconds"));

        assertThat(sender.send(URL, "token")).contains("shop.example.com did not answer in 10 seconds");
    }
}
