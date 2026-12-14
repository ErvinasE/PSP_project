package lt.vilniustech.psp.compliance_checker.persistence;

import lt.vilniustech.psp.compliance_checker.security.Action;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Records refused actions. The database lets the application add rows, not change or delete them. */
@Repository
public class AccessDenialRepository {

    private final JdbcTemplate jdbc;

    public AccessDenialRepository(JdbcTemplate jdbc)
    {
        this.jdbc = jdbc;
    }

    public void save(User user, Action action)
    {
        jdbc.update(
            "INSERT INTO access_denials (tenant_id, user_id, action) VALUES (?, ?, ?)",
            user.tenantId(), user.userId(), action.name());
    }
}
