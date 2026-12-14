package lt.vilniustech.psp.compliance_checker.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lt.vilniustech.psp.compliance_checker.security.AccessGuard;
import lt.vilniustech.psp.compliance_checker.security.Action;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Who am I: the sign-in form uses it to check the password and to show the firm and role. */
@RestController
public class MeController {

    private final AccessGuard guard;

    public MeController(AccessGuard guard)
    {
        this.guard = guard;
    }

    @GetMapping("/me")
    public Map<String, String> me(HttpServletRequest http)
    {
        User user = guard.require(http.getHeader("Authorization"), Action.READ_PROFILE);
        return Map.of("username", user.userId(), "firm", user.tenantId(), "role", user.role().name());
    }
}
