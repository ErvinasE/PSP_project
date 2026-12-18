package lt.vilniustech.psp.compliance_checker.service;

import java.util.List;
import java.util.Optional;
import lt.vilniustech.psp.compliance_checker.config.ComplianceEngineFactory;
import lt.vilniustech.psp.compliance_checker.domain.ComplianceEngine;
import lt.vilniustech.psp.compliance_checker.domain.Decision;
import lt.vilniustech.psp.compliance_checker.domain.Order;
import lt.vilniustech.psp.compliance_checker.domain.PortfolioSnapshot;
import lt.vilniustech.psp.compliance_checker.domain.RuleSettings;
import lt.vilniustech.psp.compliance_checker.persistence.DecisionRepository;
import lt.vilniustech.psp.compliance_checker.persistence.PendingOrderRepository;
import lt.vilniustech.psp.compliance_checker.persistence.PortfolioRepository;
import lt.vilniustech.psp.compliance_checker.persistence.SettingsRepository;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs one order check from start to finish: load the portfolio, its pending orders and the firm's
 * settings, ask the engine for a decision, log it, and remember the order as pending when accepted.
 * No HTTP in here (that is the controller's job) and no rules (that is the engine's job).
 */
@Service
public class OrderCheckService {

    private final PortfolioRepository portfolios;
    private final PendingOrderRepository pendingOrders;
    private final SettingsRepository settings;
    private final ComplianceEngineFactory engines;
    private final DecisionRepository decisions;

    public OrderCheckService(
        PortfolioRepository portfolios,
        PendingOrderRepository pendingOrders,
        SettingsRepository settings,
        ComplianceEngineFactory engines,
        DecisionRepository decisions)
    {
        this.portfolios = portfolios;
        this.pendingOrders = pendingOrders;
        this.settings = settings;
        this.engines = engines;
        this.decisions = decisions;
    }

    /** Empty when this tenant has no such portfolio (the controller turns that into 404). */
    @Transactional
    public Optional<Decision> check(User user, String portfolioId, Order order)
    {
        String tenantId = user.tenantId();

        // 0. Take the portfolio's lock FIRST. Orders for the same portfolio now run one at a time, so
        //    the pending orders read in step 2 already include the ones accepted just before this one.
        //    Orders for other portfolios do not wait. The lock is released when this transaction ends.
        if (!portfolios.lock(tenantId, portfolioId))
        {
            return Optional.empty();
        }

        // 1. The portfolio as it is now. No portfolio for this tenant = nothing to check.
        Optional<PortfolioSnapshot> snapshot = portfolios.loadSnapshot(tenantId, portfolioId);
        if (snapshot.isEmpty())
        {
            return Optional.empty();
        }

        // 2. Orders accepted earlier but not executed yet
        List<Order> pending = pendingOrders.loadPendingOrders(tenantId, portfolioId);

        // 3. This firm's limits, read on every request so a change applies immediately
        RuleSettings firmSettings = settings.load(tenantId);
        ComplianceEngine engine = engines.create(firmSettings);

        // 4. The decision: snapshot + pending + this order
        Decision decision = engine.check(order, snapshot.get(), pending);

        // 5. Every decision is logged, also a BLOCK
        decisions.save(user, portfolioId, order, decision);

        // 6. Only an accepted order becomes pending. A BLOCKed order will never execute.
        if (decision == Decision.ALLOW || decision == Decision.WARN)
        {
            pendingOrders.save(tenantId, portfolioId, order);
        }
        return Optional.of(decision);
    }
}
