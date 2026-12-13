package uk.piggybank.webprice;

import crawlercommons.robots.BaseRobotRules;
import crawlercommons.robots.SimpleRobotRulesParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Fetches web pages the way a well-behaved robot should.
 *
 *   - It only visits hosts on an explicit allow-list, so nobody can make the server fetch an
 *     address of their choosing.
 *   - Before the first page on a site, it reads the site's robots.txt and obeys it: a path the
 *     site asks robots to avoid is never fetched.
 *   - It waits between requests to the same site: at least minimumGap, or longer if robots.txt
 *     asks for a longer "Crawl-delay". A site asking for more than a minute is skipped.
 *   - It says who it is in the User-Agent header.
 */
public class PolitePageFetcher {

    private static final Logger log = LoggerFactory.getLogger(PolitePageFetcher.class);
    private static final Duration LONGEST_WAIT = Duration.ofMinutes(1);
    /** A site's robots.txt is read again after this long, as search engines do, so changes are noticed. */
    private static final Duration ROBOTS_KEPT_FOR = Duration.ofHours(24);

    /** A site's rules and when they were read (System.nanoTime). */
    private record Robots(BaseRobotRules rules, long readAt) {
    }

    /** Waiting, made swappable so tests can check the waits without actually waiting. */
    @FunctionalInterface
    public interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final HttpClient http;
    private final String userAgent;
    private final String robotName;
    private final Duration minimumGap;
    private final Set<String> allowedHosts;
    private final Sleeper sleeper;
    private final SimpleRobotRulesParser robotsParser = new SimpleRobotRulesParser();
    private final Map<String, Robots> robotsBySite = new ConcurrentHashMap<>();
    private final Map<String, Long> lastRequestByHost = new ConcurrentHashMap<>();

    public PolitePageFetcher(HttpClient http, String userAgent, Duration minimumGap, Set<String> allowedHosts, Sleeper sleeper) {
        this.http = http;
        this.userAgent = userAgent;
        // robots.txt rules name robots by the first word of the user agent, in lower case: "piggybank".
        this.robotName = userAgent.split("[/\\s]")[0].toLowerCase(Locale.ROOT);
        this.minimumGap = minimumGap;
        this.allowedHosts = allowedHosts.stream().map(host -> host.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        this.sleeper = sleeper;
    }

    /** The page's HTML, or empty if it may not or could not be fetched. */
    public synchronized Optional<String> fetch(URI page) {
        String scheme = page.getScheme();
        String host = page.getHost() == null ? null : page.getHost().toLowerCase(Locale.ROOT);
        if (host == null || !("https".equals(scheme) || "http".equals(scheme))) {
            return Optional.empty();
        }
        if (!allowedHosts.contains(host)) {
            log.info("Not fetching {}: {} is not on the allowed list", page, host);
            return Optional.empty();
        }

        BaseRobotRules rules = robotsFor(page);
        if (!rules.isAllowed(page.toString())) {
            log.info("Not fetching {}: the site's robots.txt asks robots not to", page);
            return Optional.empty();
        }
        Duration gap = minimumGap;
        if (rules.getCrawlDelay() > 0) {
            Duration asked = Duration.ofMillis(rules.getCrawlDelay());
            if (asked.compareTo(LONGEST_WAIT) > 0) {
                log.info("Not fetching {}: the site asks for {} between requests", page, asked);
                return Optional.empty();
            }
            gap = asked.compareTo(gap) > 0 ? asked : gap;
        }

        try {
            HttpResponse<String> response = get(page, gap);
            if (response.statusCode() == 200) {
                return Optional.of(response.body());
            }
            log.info("{} answered {}", page, response.statusCode());
        } catch (IOException failed) {
            log.info("Could not fetch {}: {}", page, failed.getMessage());
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
        return Optional.empty();
    }

    /** The site's rules, read once and then kept for a day. */
    private BaseRobotRules robotsFor(URI page) {
        String site = site(page);
        Robots robots = robotsBySite.get(site);
        if (robots == null || System.nanoTime() - robots.readAt() > ROBOTS_KEPT_FOR.toNanos()) {
            robots = new Robots(readRobots(page), System.nanoTime());
            robotsBySite.put(site, robots);
        }
        return robots.rules();
    }

    private BaseRobotRules readRobots(URI page) {
        URI robots = URI.create(site(page) + "/robots.txt");
        try {
            HttpResponse<String> response = get(robots, minimumGap);
            if (response.statusCode() == 200) {
                return robotsParser.parseContent(robots.toString(), response.body().getBytes(StandardCharsets.UTF_8),
                        "text/plain", List.of(robotName));
            }
            // The parser knows the convention: no robots.txt (404) means "allowed",
            // a server error (5xx) means "stay away for now".
            return robotsParser.failedFetch(response.statusCode());
        } catch (IOException failed) {
            return robotsParser.failedFetch(500);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return robotsParser.failedFetch(500);
        }
    }

    private HttpResponse<String> get(URI address, Duration gap) throws IOException, InterruptedException {
        waitForTurn(address.getHost().toLowerCase(Locale.ROOT), gap);
        HttpRequest request = HttpRequest.newBuilder(address)
                .header("User-Agent", userAgent)
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void waitForTurn(String host, Duration gap) throws InterruptedException {
        Long last = lastRequestByHost.get(host);
        if (last != null) {
            Duration since = Duration.ofNanos(System.nanoTime() - last);
            if (since.compareTo(gap) < 0) {
                sleeper.sleep(gap.minus(since));
            }
        }
        lastRequestByHost.put(host, System.nanoTime());
    }

    private static String site(URI page) {
        return page.getScheme() + "://" + page.getRawAuthority();
    }
}
