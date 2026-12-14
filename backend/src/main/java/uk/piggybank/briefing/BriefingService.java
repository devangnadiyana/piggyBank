package uk.piggybank.briefing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.ai.LlmClient;
import uk.piggybank.ai.LlmMessage;
import uk.piggybank.outlook.Outlook;
import uk.piggybank.outlook.OutlookService;
import uk.piggybank.price.DealVerdict;
import uk.piggybank.spending.SpendingService;
import uk.piggybank.transport.TransportService;
import uk.piggybank.watch.WatchlistService;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The morning briefing: the day's best money moves in a few sentences.
 *
 * The facts are gathered by plain code: this week's spending against the food budget, the
 * genuine drops on the watchlist, the cheapest bus ticket for the week. The language model only
 * rewrites those facts as a friendly message and is told to add no numbers of its own. Offline, or
 * if the model fails, the facts are sent as they are, so a briefing always goes out.
 */
@Service
public class BriefingService {

    private static final Logger log = LoggerFactory.getLogger(BriefingService.class);

    static final String SYSTEM = """
            You write a short, friendly morning money briefing for one person in the UK.
            Use only the facts given. Do not add, change or round any number.
            Two or three sentences, under 70 words, no greeting longer than two words.""";

    private final SpendingService spending;
    private final WatchlistService watchlist;
    private final TransportService transport;
    private final OutlookService outlooks;
    private final LlmClient llm;
    private final boolean offline;
    private final Clock clock;

    public BriefingService(SpendingService spending, WatchlistService watchlist, TransportService transport,
                           OutlookService outlooks, LlmClient llm, @Value("${piggybank.offline:true}") boolean offline,
                           Clock clock) {
        this.spending = spending;
        this.watchlist = watchlist;
        this.transport = transport;
        this.outlooks = outlooks;
        this.llm = llm;
        this.offline = offline;
        this.clock = clock;
    }

    /** The facts behind today's briefing, one per line. */
    public List<String> facts(UUID accountId) {
        List<String> facts = new ArrayList<>();
        facts.add(spending.week(accountId, LocalDate.now(clock)).describe());

        // With balances on the money page: what is safe to spend, and the most important heads-up.
        Outlook outlook = outlooks.outlook(accountId);
        if (outlook.balances().known()) {
            facts.add(outlook.untilPayLine());
            outlook.headsUps().stream().findFirst().ifPresent(headsUp -> facts.add("Heads-up: " + headsUp.text()));
        }

        List<WatchlistService.WatchView> drops = watchlist.list(accountId).stream()
                .filter(item -> item.verdict() == DealVerdict.Kind.GENUINE_DROP)
                .limit(3)
                .toList();
        for (WatchlistService.WatchView drop : drops) {
            facts.add("Deal: " + drop.productName() + " at " + drop.latestStore() + ", " + drop.summary());
        }

        if (!transport.fares(accountId).isEmpty()) {
            try {
                facts.add("Buses: " + transport.cheapest(accountId).describe());
            } catch (ResponseStatusException cannotWorkItOut) {
                // Not enough fare information for a bus tip today; the rest of the briefing still goes.
            }
        }
        return facts;
    }

    public String compose(UUID accountId) {
        String facts = String.join("\n", facts(accountId));
        if (offline) {
            return facts;
        }
        try {
            String written = llm.reply(SYSTEM, List.of(LlmMessage.user(facts)), List.of(), 300).text();
            return written.isBlank() ? facts : written;
        } catch (RuntimeException failed) {
            log.warn("Could not write the briefing with the model, sending the plain facts: {}", failed.getMessage());
            return facts;
        }
    }
}
