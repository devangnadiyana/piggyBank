package uk.piggybank.transport;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.money.Money;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Bus fares and travel plans, and the question that ties them together: what is the cheapest
 * way to pay for this week's trips?
 */
@Service
public class TransportService {

    private final FareProductRepository fares;
    private final TravelPlanRepository plans;
    private final Clock clock;

    public TransportService(FareProductRepository fares, TravelPlanRepository plans, Clock clock) {
        this.fares = fares;
        this.plans = plans;
        this.clock = clock;
    }

    @Transactional
    public FareProduct addFare(UUID accountId, String operator, String name, FareKind kind, Money price) {
        return fares.save(new FareProduct(accountId, operator.strip(), name.strip(), kind, price, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<FareProduct> fares(UUID accountId) {
        return fares.findByAccountIdOrderByKindAscPriceAsc(accountId);
    }

    @Transactional
    public void deleteFare(UUID accountId, UUID fareId) {
        FareProduct fare = fares.findByIdAndAccountId(fareId, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such fare."));
        fares.delete(fare);
    }

    /** The saved plan, or an empty week when none has been saved yet. */
    @Transactional(readOnly = true)
    public TravelPlan plan(UUID accountId) {
        return plans.findById(accountId).orElseGet(() -> new TravelPlan(accountId));
    }

    @Transactional
    public TravelPlan setPlan(UUID accountId, int[] tripsMondayToSunday) {
        TravelPlan plan = plans.findById(accountId).orElseGet(() -> new TravelPlan(accountId));
        plan.setTrips(tripsMondayToSunday);
        return plans.save(plan);
    }

    @Transactional(readOnly = true)
    public CheapestTicket.Plan cheapest(UUID accountId) {
        List<CheapestTicket.Fare> options = fares(accountId).stream()
                .map(fare -> new CheapestTicket.Fare(fare.getOperator() + " " + fare.getName(), fare.getKind(), fare.getPrice()))
                .toList();
        try {
            return CheapestTicket.plan(plan(accountId).trips(), options);
        } catch (IllegalArgumentException cannotWorkItOut) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, cannotWorkItOut.getMessage());
        }
    }
}
