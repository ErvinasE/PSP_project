package lt.vilniustech.psp.compliance_checker.api;

import java.util.Optional;
import lt.vilniustech.psp.compliance_checker.auth.AccessPolicy;
import lt.vilniustech.psp.compliance_checker.auth.Action;
import lt.vilniustech.psp.compliance_checker.auth.User;
import lt.vilniustech.psp.compliance_checker.persistence.AccessDenialRepository;
import lt.vilniustech.psp.compliance_checker.persistence.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * The door every endpoint goes through: who is calling (401), and may their role do this (403).
 */
@Component
public class AccessGuard {

    private final UserRepository users;
    private final AccessDenialRepository denials;

    public AccessGuard(UserRepository users, AccessDenialRepository denials)
    {
        this.users = users;
        this.denials = denials;
    }

    /** Returns the caller, or throws: Spring turns the exception into the 401 or 403 answer. */
    public User require(String apiKey, Action action)
    {
        Optional<User> user = users.findByApiKey(apiKey);
        if (user.isEmpty())
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (!AccessPolicy.isAllowed(user.get().role(), action))
        {
            denials.save(user.get(), action);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user.get();
    }
}
