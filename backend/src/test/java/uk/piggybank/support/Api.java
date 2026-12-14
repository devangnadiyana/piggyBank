package uk.piggybank.support;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Calls the running app over real HTTP, the way the phone will. It never throws for a 4xx or
 * 5xx: it hands back the status and the body, so a test can check errors as easily as successes.
 */
public class Api {

    /** A status code and the JSON that came with it (a Map for an object, a List for an array). */
    public record Reply(int status, Object body) {

        @SuppressWarnings("unchecked")
        public Map<String, Object> json() {
            return (Map<String, Object>) body;
        }

        @SuppressWarnings("unchecked")
        public List<Map<String, Object>> list() {
            return (List<Map<String, Object>>) body;
        }

        public Object get(String key) {
            return json().get(key);
        }

        public String string(String key) {
            Object value = json().get(key);
            return value == null ? null : value.toString();
        }
    }

    private final RestClient http;
    private String token;
    private String email;

    public Api(String baseUrl) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
    }

    /** Signs up a new person with a unique email and keeps their token for later calls. */
    public Api signUp() {
        email = "person-" + UUID.randomUUID() + "@example.com";
        Reply reply = post("/api/auth/register", Map.of("email", email, "password", "correct horse battery", "displayName", "Test"));
        if (reply.status() != 201) {
            throw new IllegalStateException("Sign-up failed: " + reply);
        }
        token = reply.string("token");
        return this;
    }

    /**
     * Signs up a person with this exact email, or logs them in if an earlier test run already
     * signed them up. For the one person whose money page is connected.
     */
    public Api signUpOrLogIn(String email) {
        this.email = email;
        Reply reply = post("/api/auth/register", Map.of("email", email, "password", "correct horse battery", "displayName", "Test"));
        if (reply.status() == 409) {
            reply = post("/api/auth/login", Map.of("email", email, "password", "correct horse battery"));
        }
        if (reply.status() != 200 && reply.status() != 201) {
            throw new IllegalStateException("Could not sign up or log in " + email + ": " + reply);
        }
        token = reply.string("token");
        return this;
    }

    public Api withToken(String token) {
        this.token = token;
        return this;
    }

    public String email() {
        return email;
    }

    public Reply get(String path) {
        return call(HttpMethod.GET, path, null, false);
    }

    public Reply getList(String path) {
        return call(HttpMethod.GET, path, null, true);
    }

    public Reply post(String path, Object body) {
        return call(HttpMethod.POST, path, body, false);
    }

    public Reply put(String path, Object body) {
        return call(HttpMethod.PUT, path, body, false);
    }

    public Reply delete(String path) {
        return call(HttpMethod.DELETE, path, null, false);
    }

    /** Sends a file the way a phone uploads a photo: a multipart form with one part called "image". */
    public Reply upload(String path, byte[] file, String contentType) {
        // The file, with a file name so the server treats it as an uploaded file rather than a text field.
        ByteArrayResource photo = new ByteArrayResource(file) {
            @Override
            public String getFilename() {
                return "receipt.jpg";
            }
        };
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(contentType));
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("image", new HttpEntity<>(photo, partHeaders));

        RestClient.RequestBodySpec request = http.post().uri(path).contentType(MediaType.MULTIPART_FORM_DATA);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        return request.body(parts).exchange((sent, response) -> {
            int status = response.getStatusCode().value();
            return new Reply(status, response.bodyTo(Map.class));
        });
    }

    private Reply call(HttpMethod method, String path, Object body, boolean expectList) {
        RestClient.RequestBodySpec request = http.method(method).uri(path);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return request.exchange((sent, response) -> {
            int status = response.getStatusCode().value();
            // Errors always come back as a JSON object (a "problem detail"), even from list addresses.
            Class<?> shape = expectList && status < 400 ? List.class : Map.class;
            return new Reply(status, response.bodyTo(shape));
        });
    }
}
