package uk.piggybank.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.UUID;

/**
 * The phone calls this once after login, so alerts can reach it.
 */
@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    public record DeviceRequest(
            @NotBlank
            @Pattern(regexp = "Expo(nent)?PushToken\\[[^\\]]+\\]", message = "must be an Expo push token")
            String token) {
    }

    private final DeviceTokenRepository devices;
    private final Clock clock;

    public DeviceController(DeviceTokenRepository devices, Clock clock) {
        this.devices = devices;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void register(@AuthenticationPrincipal Jwt token, @Valid @RequestBody DeviceRequest request) {
        UUID me = Me.id(token);
        devices.findByToken(request.token()).ifPresentOrElse(
                existing -> existing.moveTo(me),
                () -> devices.save(new DeviceToken(me, request.token(), clock.instant())));
    }
}
