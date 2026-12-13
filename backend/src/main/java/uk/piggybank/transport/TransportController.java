package uk.piggybank.transport;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;
import uk.piggybank.money.Amounts;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/transport")
public class TransportController {

    public record FareRequest(@NotBlank @Size(max = 80) String operator,
                              @NotBlank @Size(max = 120) String name,
                              @NotNull FareKind kind,
                              @NotBlank String price) {
    }

    public record FareView(UUID id, String operator, String name, FareKind kind, String price) {
        static FareView of(FareProduct fare) {
            return new FareView(fare.getId(), fare.getOperator(), fare.getName(), fare.getKind(), fare.getPrice().toPlainString());
        }
    }

    /** Trips on each day of a usual week; at most 20 a day. */
    public record PlanBody(@Min(0) @Max(20) int monday, @Min(0) @Max(20) int tuesday, @Min(0) @Max(20) int wednesday,
                           @Min(0) @Max(20) int thursday, @Min(0) @Max(20) int friday,
                           @Min(0) @Max(20) int saturday, @Min(0) @Max(20) int sunday) {
        int[] trips() {
            return new int[]{monday, tuesday, wednesday, thursday, friday, saturday, sunday};
        }

        static PlanBody of(TravelPlan plan) {
            int[] t = plan.trips();
            return new PlanBody(t[0], t[1], t[2], t[3], t[4], t[5], t[6]);
        }
    }

    public record DayView(String day, int trips, String tickets, String cost) {
    }

    public record CheapestView(int trips, String total, String weekTicket, List<DayView> days,
                               String allSingles, String savingAgainstSingles, String summary) {
        static CheapestView of(CheapestTicket.Plan plan) {
            return new CheapestView(plan.trips(), plan.total().toPlainString(),
                    plan.weekTicket() == null ? null : plan.weekTicket().name(),
                    plan.days().stream().map(d -> new DayView(d.day().name(), d.trips(), d.tickets(), d.cost().toPlainString())).toList(),
                    Amounts.plain(plan.allSingles()), Amounts.plain(plan.savingAgainstSingles()), plan.describe());
        }
    }

    private final TransportService transport;

    public TransportController(TransportService transport) {
        this.transport = transport;
    }

    @GetMapping("/fares")
    public List<FareView> fares(@AuthenticationPrincipal Jwt token) {
        return transport.fares(Me.id(token)).stream().map(FareView::of).toList();
    }

    @PostMapping("/fares")
    @ResponseStatus(HttpStatus.CREATED)
    public FareView addFare(@AuthenticationPrincipal Jwt token, @Valid @RequestBody FareRequest request) {
        return FareView.of(transport.addFare(Me.id(token), request.operator(), request.name(), request.kind(),
                Amounts.notNegative("price", request.price())));
    }

    @DeleteMapping("/fares/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFare(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        transport.deleteFare(Me.id(token), id);
    }

    @GetMapping("/plan")
    public PlanBody plan(@AuthenticationPrincipal Jwt token) {
        return PlanBody.of(transport.plan(Me.id(token)));
    }

    @PutMapping("/plan")
    public PlanBody setPlan(@AuthenticationPrincipal Jwt token, @Valid @RequestBody PlanBody body) {
        return PlanBody.of(transport.setPlan(Me.id(token), body.trips()));
    }

    @GetMapping("/cheapest")
    public CheapestView cheapest(@AuthenticationPrincipal Jwt token) {
        return CheapestView.of(transport.cheapest(Me.id(token)));
    }
}
