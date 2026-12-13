package uk.piggybank.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * The one place that talks to Anthropic's Messages API (POST /v1/messages). The receipt reader
 * and the agent both build a request and hand it here.
 *
 * Every call: checks there is a key (503 if not), spends one unit of the daily AI allowance (429
 * when it is gone), and turns any problem on Anthropic's side into a 502 with a short reason. The
 * address is a setting, so a test can point this class at a pretend server on the same machine.
 */
public class AnthropicMessages {

    private static final Logger log = LoggerFactory.getLogger(AnthropicMessages.class);

    private final RestClient http;
    private final String baseUrl;
    private final String apiKey;
    private final AiAllowance allowance;

    public AnthropicMessages(RestClient http, String baseUrl, String apiKey, AiAllowance allowance) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.allowance = allowance;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> send(Map<String, Object> request) {
        if (apiKey == null || apiKey.isBlank()) {
            // 503 = not available right now. Clearer than letting Anthropic answer 401, which would
            // look like a bug in this app.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No Anthropic key. Set the ANTHROPIC_API_KEY environment variable, or run with PIGGYBANK_OFFLINE=true.");
        }
        allowance.spend();

        Map<String, Object> response;
        try {
            response = http.post()
                    .uri(baseUrl + "/v1/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException refused) {
            // Anthropic answered, but with an error: a wrong key, a retired model, no credit left.
            log.warn("Anthropic answered {}: {}", refused.getStatusCode().value(), shorten(refused.getResponseBodyAsString()));
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Anthropic answered " + refused.getStatusCode().value() + ": " + shorten(refused.getResponseBodyAsString()));
        } catch (RestClientException unreachable) {
            // No answer at all: no network, or it took too long.
            log.warn("Could not reach Anthropic: {}", unreachable.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not reach Anthropic: " + unreachable.getMessage());
        }

        if (response == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Anthropic sent an empty answer.");
        }
        if ("refusal".equals(response.get("stop_reason"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "The AI declined to answer that.");
        }
        return response;
    }

    private static String shorten(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }
}
