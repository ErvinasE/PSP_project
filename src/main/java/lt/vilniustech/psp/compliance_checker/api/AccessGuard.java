package lt.vilniustech.psp.compliance_checker.api;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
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
 * The caller proves who they are with HTTP Basic: "Authorization: Basic base64(username:password)".
 * Base64 is not encryption, so a real deployment needs HTTPS.
 */
@Component
public class AccessGuard {

    private static final String BASIC = "Basic ";

    private final UserRepository users;
    private final AccessDenialRepository denials;

    public AccessGuard(UserRepository users, AccessDenialRepository denials)
    {
        this.users = users;
        this.denials = denials;
    }

    /** Returns the caller, or throws: Spring turns the exception into the 401 or 403 answer. */
    public User require(String authorization, Action action)
    {
        Optional<User> user = authenticate(authorization);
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

    // Empty for a missing or malformed header, an unknown username and a wrong password
    private Optional<User> authenticate(String authorization)
    {
        if (authorization == null || !authorization.startsWith(BASIC))
        {
            return Optional.empty();
        }
        String login;
        try
        {
            byte[] decoded = Base64.getDecoder().decode(authorization.substring(BASIC.length()));
            login = new String(decoded, StandardCharsets.UTF_8);
        }
        catch (IllegalArgumentException e)
        {
            return Optional.empty();
        }
        // A password may contain ':', a username may not, so split at the first one
        int colon = login.indexOf(':');
        if (colon < 0)
        {
            return Optional.empty();
        }
        return users.findByLogin(login.substring(0, colon), login.substring(colon + 1));
    }
}
