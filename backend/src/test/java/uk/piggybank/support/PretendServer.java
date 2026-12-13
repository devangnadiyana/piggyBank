package uk.piggybank.support;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A tiny web server a test starts on this machine to play the part of Anthropic, Expo or a shop's
 * website. Not a test itself: a tool the tests share.
 *
 * It answers each path with whatever the test told it to (anything else gets the default answer),
 * and it remembers the last request, so a test can check exactly what our code sent. Nothing
 * leaves the machine and nothing costs money. HttpServer is part of Java itself.
 */
public class PretendServer implements AutoCloseable {

    private record Answer(int status, String contentType, byte[] body) {
    }

    private final HttpServer server;
    private final Map<String, Answer> answersByPath = new ConcurrentHashMap<>();
    private volatile Answer defaultAnswer = new Answer(404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));

    private final AtomicInteger calls = new AtomicInteger();
    private final Map<String, AtomicInteger> callsByPath = new ConcurrentHashMap<>();
    private volatile String method;
    private volatile String path;
    private volatile Headers headers;
    private volatile byte[] body = new byte[0];

    public PretendServer() throws IOException {
        // Port 0 = any free port. 127.0.0.1 = this machine and nowhere else.
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            method = exchange.getRequestMethod();
            path = exchange.getRequestURI().getRawPath();
            headers = exchange.getRequestHeaders();
            body = exchange.getRequestBody().readAllBytes();
            calls.incrementAndGet();
            callsByPath.computeIfAbsent(path, any -> new AtomicInteger()).incrementAndGet();

            Answer answer = answersByPath.getOrDefault(path, defaultAnswer);
            exchange.getResponseHeaders().add("Content-Type", answer.contentType());
            exchange.sendResponseHeaders(answer.status(), answer.body().length == 0 ? -1 : answer.body().length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(answer.body());
            }
        });
        server.start();
    }

    /** The address to give the class under test in place of the real service's. */
    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Every path not given its own answer gets this one. */
    public PretendServer willAnswer(int status, String contentType, String answer) {
        defaultAnswer = new Answer(status, contentType, answer.getBytes(StandardCharsets.UTF_8));
        return this;
    }

    public PretendServer willAnswer(String path, int status, String contentType, String answer) {
        answersByPath.put(path, new Answer(status, contentType, answer.getBytes(StandardCharsets.UTF_8)));
        return this;
    }

    public int calls() {
        return calls.get();
    }

    public int calls(String path) {
        AtomicInteger count = callsByPath.get(path);
        return count == null ? 0 : count.get();
    }

    public String method() {
        return method;
    }

    public String path() {
        return path;
    }

    /** One header of the last request. Capitals in the name do not matter. */
    public String header(String name) {
        return headers == null ? null : headers.getFirst(name);
    }

    public String bodyAsText() {
        return new String(body, StandardCharsets.UTF_8);
    }

    /** Stops the server: also how a test pretends a service is down. */
    @Override
    public void close() {
        server.stop(0);
    }
}
