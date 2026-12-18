package lt.vilniustech.psp.compliance_checker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import lt.vilniustech.psp.compliance_checker.domain.Decision;
import lt.vilniustech.psp.compliance_checker.domain.Order;
import lt.vilniustech.psp.compliance_checker.domain.TradeType;
import lt.vilniustech.psp.compliance_checker.persistence.PendingOrderRepository;
import lt.vilniustech.psp.compliance_checker.security.Role;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * SCA-3: 100 identical orders for one portfolio, sent at the same moment.
 * Not {@code @Transactional}: every thread needs its own real transaction, and the threads must
 * see each other's committed orders. Because of that the test cleans up after itself, as the
 * database owner (the application's own role may not delete decision records).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class OrderCheckConcurrencyTest {

    private static final int ORDERS = 100;
    private static final long SHARES_PER_ORDER = 1_000L; // EUR 100,000 = 0.10% of the 100,000,000 NAV
    private static final int SECONDS_TO_WAIT = 60;

    @Autowired
    private OrderCheckService service;

    @Autowired
    private PendingOrderRepository pendingOrders;

    @Autowired
    private Environment environment;

    private JdbcTemplate owner;

    @BeforeEach
    void connectAsOwnerAndStartClean()
    {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
            environment.getProperty("spring.flyway.url"),
            environment.getProperty("spring.flyway.user"),
            environment.getProperty("spring.flyway.password"));
        owner = new JdbcTemplate(dataSource);
        removeWhatTheTestCreates();
    }

    @AfterEach
    void leaveNothingBehind()
    {
        removeWhatTheTestCreates();
    }

    @Test
    void hundredSimultaneousOrdersNeverBreakTheLimit() throws Exception
    {
        // Start 8.50% of X. Each order adds 0.10%: 4 are ALLOW (8.6 - 8.9), 11 are WARN (9.0 - 10.0,
        // 10.00% exactly is still allowed), and the other 85 would pass 10% and are BLOCK.
        Map<Decision, Integer> counts = sendAllAtTheSameMoment();

        assertThat(counts.get(Decision.ALLOW)).isEqualTo(4);
        assertThat(counts.get(Decision.WARN)).isEqualTo(11);
        assertThat(counts.get(Decision.BLOCK)).isEqualTo(85);
        assertThat(pendingOrders.loadPendingOrders("firm-a", "P1")).hasSize(15);
        assertThat(sharesOfXEquityPending()).isEqualTo(15 * SHARES_PER_ORDER);
    }

    /** Every thread waits at the latch; one countDown releases all of them together. */
    private Map<Decision, Integer> sendAllAtTheSameMoment() throws Exception
    {
        ExecutorService threads = Executors.newFixedThreadPool(ORDERS);
        CountDownLatch allReady = new CountDownLatch(ORDERS);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Decision>> answers = new ArrayList<>();
        for (int i = 0; i < ORDERS; i++)
        {
            answers.add(threads.submit(new CheckTask(allReady, go)));
        }
        allReady.await(SECONDS_TO_WAIT, TimeUnit.SECONDS);
        go.countDown();

        Map<Decision, Integer> counts = new EnumMap<>(Decision.class);
        for (Decision decision : Decision.values())
        {
            counts.put(decision, 0);
        }
        for (Future<Decision> answer : answers)
        {
            Decision decision = answer.get(SECONDS_TO_WAIT, TimeUnit.SECONDS);
            counts.put(decision, counts.get(decision) + 1);
        }
        threads.shutdown();
        return counts;
    }

    private long sharesOfXEquityPending()
    {
        long total = 0;
        for (Order order : pendingOrders.loadPendingOrders("firm-a", "P1"))
        {
            total += order.quantity();
        }
        return total;
    }

    private void removeWhatTheTestCreates()
    {
        owner.update("DELETE FROM decisions WHERE tenant_id = 'firm-a'");
        owner.update("DELETE FROM pending_orders WHERE tenant_id = 'firm-a'");
    }

    /** One simulated client: get ready, wait for the signal, send the order, return the decision. */
    private final class CheckTask implements Callable<Decision> {

        private final CountDownLatch allReady;
        private final CountDownLatch go;

        CheckTask(CountDownLatch allReady, CountDownLatch go)
        {
            this.allReady = allReady;
            this.go = go;
        }

        @Override
        public Decision call() throws Exception
        {
            User manager = new User("firm-a", "a-manager", Role.PORTFOLIO_MANAGER);
            Order order = new Order("X-EQ", TradeType.BUY, SHARES_PER_ORDER);
            allReady.countDown();
            go.await();
            return service.check(manager, "P1", order).orElseThrow();
        }
    }
}
