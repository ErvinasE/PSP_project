package lt.vilniustech.psp.compliance_checker.persistence;

import java.util.Optional;
import lt.vilniustech.psp.compliance_checker.auth.ApiKeyHasher;
import lt.vilniustech.psp.compliance_checker.auth.Role;
import lt.vilniustech.psp.compliance_checker.auth.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.rowset.SqlRowSet;
import org.springframework.stereotype.Repository;

/**
 * Finds the user an API key belongs to. This is the one query without "WHERE tenant_id = ?":
 * it is the lookup that PRODUCES the tenant. Only the hash of the key is sent to the database.
 */
@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc)
    {
        this.jdbc = jdbc;
    }

    /** Empty when the key is missing or nobody has it (the caller turns that into 401). */
    public Optional<User> findByApiKey(String apiKey)
    {
        if (apiKey == null)
        {
            return Optional.empty();
        }
        SqlRowSet rows = jdbc.queryForRowSet(
            "SELECT tenant_id, user_id, role FROM users WHERE api_key_hash = ?",
            ApiKeyHasher.hash(apiKey));
        if (!rows.next())
        {
            return Optional.empty();
        }
        Role role = Role.valueOf(rows.getString("role"));
        return Optional.of(new User(rows.getString("tenant_id"), rows.getString("user_id"), role));
    }
}
