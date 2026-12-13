package lt.vilniustech.psp.compliance_checker;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** The Authorization header of the seeded demo users (V5): their password is "demo-" + username. */
public final class TestLogins {

    private TestLogins()
    {
    }

    public static String basic(String username)
    {
        return basic(username, "demo-" + username);
    }

    public static String basic(String username, String password)
    {
        byte[] login = (username + ":" + password).getBytes(StandardCharsets.UTF_8);
        return "Basic " + Base64.getEncoder().encodeToString(login);
    }
}
