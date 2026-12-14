package lt.vilniustech.psp.compliance_checker.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Optional;
import lt.vilniustech.psp.compliance_checker.api.request.CheckOrderRequest;
import lt.vilniustech.psp.compliance_checker.api.response.CheckOrderResponse;
import lt.vilniustech.psp.compliance_checker.domain.Decision;
import lt.vilniustech.psp.compliance_checker.security.AccessGuard;
import lt.vilniustech.psp.compliance_checker.security.Action;
import lt.vilniustech.psp.compliance_checker.security.User;
import lt.vilniustech.psp.compliance_checker.service.OrderCheckService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The HTTP layer: who may do this (AccessGuard), then the service, then a status code.
 * No business rules and no SQL in here.
 */
@RestController
public class OrderCheckController {

    private final AccessGuard guard;
    private final OrderCheckService service;

    public OrderCheckController(AccessGuard guard, OrderCheckService service)
    {
        this.guard = guard;
        this.service = service;
    }

    @PostMapping("/orders/check")
    public ResponseEntity<CheckOrderResponse> check(
        @Valid @RequestBody CheckOrderRequest request,
        HttpServletRequest http)
    {
        // The tenant comes only from the user who signed in, never from the body.
        User user = guard.require(http.getHeader("Authorization"), Action.CHECK_ORDER);

        // Empty = this tenant has no such portfolio (also another tenant's portfolio).
        Optional<Decision> decision = service.check(user, request.portfolioId(), request.toOrder());
        if (decision.isEmpty())
        {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(new CheckOrderResponse(decision.get()));
    }
}
