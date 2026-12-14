package lt.vilniustech.psp.compliance_checker.persistence;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import lt.vilniustech.psp.compliance_checker.domain.Decision;
import lt.vilniustech.psp.compliance_checker.domain.Order;
import lt.vilniustech.psp.compliance_checker.security.User;

/** The decision log: add and read. Every query is filtered by tenant_id. */
@Repository
public class DecisionRepository {

    private static final String SELECT = "SELECT decision_id, portfolio_id, submitted_by, instrument,"
        + " trade_type, quantity, decision, created_at FROM decisions WHERE tenant_id = ?";

    private final JdbcTemplate jdbc;

    public DecisionRepository(JdbcTemplate jdbc)
    {
        this.jdbc = jdbc;
    }

    public void save(User user, String portfolioId, Order order, Decision decision)
    {
        jdbc.update(
            "INSERT INTO decisions (tenant_id, portfolio_id, submitted_by, instrument, trade_type,"
                + " quantity, decision) VALUES (?, ?, ?, ?, ?, ?, ?)",
            user.tenantId(), portfolioId, user.userId(), order.instrument(), order.tradeType().name(),
            order.quantity(), decision.name());
    }

    /** All records of one firm, oldest first. Each row becomes one JSON object: column name, value. */
    public List<Map<String, Object>> findAll(String tenantId)
    {
        return jdbc.queryForList(SELECT + " ORDER BY decision_id", tenantId);
    }

    /** One record, as a list of one. Empty when this firm has no record with that number. */
    public List<Map<String, Object>> findById(String tenantId, long decisionId)
    {
        return jdbc.queryForList(SELECT + " AND decision_id = ?", tenantId, decisionId);
    }
}
