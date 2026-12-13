package uk.piggybank.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import uk.piggybank.agent.ScriptedLlmClient;
import uk.piggybank.ai.AiAllowance;
import uk.piggybank.ai.AnthropicLlmClient;
import uk.piggybank.ai.AnthropicMessages;
import uk.piggybank.ai.LlmClient;
import uk.piggybank.alert.ExpoPushNotifier;
import uk.piggybank.alert.LoggingPushNotifier;
import uk.piggybank.alert.PushNotifier;
import uk.piggybank.receipt.AnthropicReceiptReader;
import uk.piggybank.receipt.ReceiptReader;
import uk.piggybank.receipt.SampleReceiptReader;

import java.time.Clock;

/**
 * Decides which outside services the app runs with.
 *
 * With piggybank.offline=true it uses the stand-ins: a sample receipt reader, a scripted agent
 * and push notifications written to the log. No keys are needed and nothing costs money, which is
 * how it runs on a laptop and in the tests. With offline=false it uses the real services:
 * Anthropic for receipts and the agent, Expo for push notifications.
 */
@Configuration
public class ProviderConfig {

    @Bean
    public AnthropicMessages anthropicMessages(RestClient http, AiAllowance allowance,
                                               @Value("${piggybank.anthropic.url:https://api.anthropic.com}") String url,
                                               @Value("${piggybank.anthropic.api-key:}") String apiKey) {
        return new AnthropicMessages(http, url, apiKey, allowance);
    }

    @Bean
    public ReceiptReader receiptReader(@Value("${piggybank.offline:true}") boolean offline,
                                       @Value("${piggybank.anthropic.model}") String model,
                                       AnthropicMessages anthropic, Clock clock) {
        return offline ? new SampleReceiptReader(clock) : new AnthropicReceiptReader(anthropic, model);
    }

    @Bean
    public LlmClient llmClient(@Value("${piggybank.offline:true}") boolean offline,
                               @Value("${piggybank.anthropic.model}") String model,
                               AnthropicMessages anthropic) {
        return offline ? new ScriptedLlmClient() : new AnthropicLlmClient(anthropic, model);
    }

    @Bean
    public PushNotifier pushNotifier(@Value("${piggybank.offline:true}") boolean offline,
                                     @Value("${piggybank.expo.url:https://exp.host}") String url,
                                     @Value("${piggybank.expo.access-token:}") String accessToken,
                                     RestClient http) {
        return offline ? new LoggingPushNotifier() : new ExpoPushNotifier(http, url, accessToken);
    }
}
