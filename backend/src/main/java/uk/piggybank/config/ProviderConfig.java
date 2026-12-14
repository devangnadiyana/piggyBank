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
import uk.piggybank.finance.FinanceSource;
import uk.piggybank.finance.SampleFinanceSource;
import uk.piggybank.finance.notion.NotionClient;
import uk.piggybank.finance.notion.NotionFinanceSource;
import uk.piggybank.finance.notion.NotionIds;
import uk.piggybank.receipt.AnthropicReceiptReader;
import uk.piggybank.receipt.ReceiptReader;
import uk.piggybank.receipt.SampleReceiptReader;

import java.time.Clock;

/**
 * Decides which outside services the app runs with.
 *
 * With piggybank.offline=true it uses the stand-ins: a sample receipt reader, a scripted agent,
 * push notifications written to the log and a sample money page. No keys are needed and nothing
 * costs money, which is how it runs on a laptop and in the tests. With offline=false it uses the
 * real services: Anthropic for receipts and the agent, Expo for push notifications. The money page
 * is read from Notion whenever a Notion token and page are set.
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

    /**
     * The money page. Notion when a token and a page are set; otherwise the made-up sample when
     * offline, and nothing at all when online (so a real person never sees made-up money).
     */
    @Bean
    public FinanceSource financeSource(@Value("${piggybank.offline:true}") boolean offline,
                                       @Value("${piggybank.notion.url:https://api.notion.com}") String url,
                                       @Value("${piggybank.notion.token:}") String token,
                                       @Value("${piggybank.notion.version:2026-03-11}") String version,
                                       @Value("${piggybank.notion.page:}") String page,
                                       RestClient http, Clock clock) {
        if (!token.isBlank() && !page.isBlank()) {
            return new NotionFinanceSource(new NotionClient(http, url, token.strip(), version), NotionIds.parse(page), clock);
        }
        return offline ? new SampleFinanceSource(clock) : FinanceSource.NONE;
    }

    @Bean
    public PushNotifier pushNotifier(@Value("${piggybank.offline:true}") boolean offline,
                                     @Value("${piggybank.expo.url:https://exp.host}") String url,
                                     @Value("${piggybank.expo.access-token:}") String accessToken,
                                     RestClient http) {
        return offline ? new LoggingPushNotifier() : new ExpoPushNotifier(http, url, accessToken);
    }
}
