package uk.piggybank.agent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;

import java.util.UUID;

@RestController
public class AgentController {

    /** conversationId is left out for a new conversation and sent back to continue one. */
    public record ChatRequest(@NotBlank @Size(max = 2000) String message, UUID conversationId) {
    }

    private final AgentService agent;

    public AgentController(AgentService agent) {
        this.agent = agent;
    }

    @PostMapping("/api/agent/chat")
    public AgentService.Reply chat(@AuthenticationPrincipal Jwt token, @Valid @RequestBody ChatRequest request) {
        return agent.chat(Me.id(token), request.conversationId(), request.message().strip());
    }
}
