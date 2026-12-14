package lt.vilniustech.psp.compliance_checker.persistence;

import java.util.Optional;
import lt.vilniustech.psp.compliance_checker.security.Role;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.rowset.SqlRowSet;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Repository;

/**
 * Finds the user a username and password belong to. This is the one query without
 * "WHERE tenant_id = ?": it is the lookup that PRODUCES the tenant.
 */
@Repository
public class UserRepository {

    // Compared against when the username is unknown, so that the answer takes as long
    // as for a wrong password and the time does not tell which usernames exist.
    private static final String UNUSED_HASH = "$2a$10$.EYQN0f/oExseN7H5grFmuQr70c7oOQDI049SYC.B.4JJvKO9rhuC";

    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc)
    {
        this.jdbc = jdbc;
    }

    /** Empty when there is no such user or the password is wrong (the caller turns that into 401). */
    public Optional<User> findByLogin(String username, String password)
    {
        SqlRowSet rows = jdbc.queryForRowSet(
            "SELECT tenant_id, user_id, role, password_hash FROM users WHERE user_id = ?", username);
        if (!rows.next())
        {
            passwords.matches(password, UNUSED_HASH);
            return Optional.empty();
        }
        // BCrypt reads the salt out of the stored hash and hashes the given password the same way
        if (!passwords.matches(password, rows.getString("password_hash")))
        {
            return Optional.empty();
        }
        Role role = Role.valueOf(rows.getString("role"));
        return Optional.of(new User(rows.getString("tenant_id"), rows.getString("user_id"), role));
    }
}
