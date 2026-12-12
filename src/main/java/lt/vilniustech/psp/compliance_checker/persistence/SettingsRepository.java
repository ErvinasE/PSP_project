package lt.vilniustech.psp.compliance_checker.persistence;

import lt.vilniustech.psp.compliance_checker.domain.BasisPoints;
import lt.vilniustech.psp.compliance_checker.domain.RuleSettings;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.rowset.SqlRowSet;
import org.springframework.stereotype.Repository;

/** Reads and changes one firm's rule settings. Both queries are filtered by tenant_id. */
@Repository
public class SettingsRepository {

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc)
    {
        this.jdbc = jdbc;
    }

    /** Fails closed: a firm without settings gets an error, never a made-up default limit. */
    public RuleSettings load(String tenantId)
    {
        SqlRowSet rows = jdbc.queryForRowSet(
            "SELECT issuer_limit_bp, issuer_warning_bp FROM firm_settings WHERE tenant_id = ?",
            tenantId);
        if (!rows.next())
        {
            throw new IllegalStateException("no rule settings for tenant " + tenantId);
        }
        BasisPoints limit = new BasisPoints(rows.getInt("issuer_limit_bp"));
        BasisPoints warning = new BasisPoints(rows.getInt("issuer_warning_bp"));
        return new RuleSettings(limit, warning);
    }

    public void update(String tenantId, RuleSettings settings)
    {
        jdbc.update(
            "UPDATE firm_settings SET issuer_limit_bp = ?, issuer_warning_bp = ? WHERE tenant_id = ?",
            settings.issuerLimit().value(), settings.issuerWarning().value(), tenantId);
    }
}
