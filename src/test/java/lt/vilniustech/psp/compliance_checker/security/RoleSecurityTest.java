package lt.vilniustech.psp.compliance_checker.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import static lt.vilniustech.psp.compliance_checker.TestLogins.basic;

import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import lt.vilniustech.psp.compliance_checker.security.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * SEC-2, separation of duties: every endpoint is tried by every role of both firms.
 * A forbidden attempt must get 403 and be recorded; an allowed one must get 200.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoleSecurityTest {

    private static final int OK = 200;
    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everyRoleOnEveryEndpointForBothFirms() throws Exception
    {
        int allowed = 0;
        int rejected = 0;
        for (SecuredEndpoint endpoint : SecuredEndpoint.all())
        {
            for (String firm : List.of("a", "b"))
            {
                for (Role role : Role.values())
                {
                    int answer = attempt(endpoint, firm, role);
                    if (endpoint.allowedRoles.contains(role))
                    {
                        assertThat(answer).as("%s %s as %s of %s", endpoint.method, endpoint.path, role, firm)
                            .isEqualTo(OK);
                        allowed++;
                    }
                    else
                    {
                        assertThat(answer).as("%s %s as %s of %s", endpoint.method, endpoint.path, role, firm)
                            .isEqualTo(FORBIDDEN);
                        rejected++;
                    }
                }
            }
        }

        // 6 endpoints x 2 firms x 3 roles = 36 attempts
        assertThat(allowed).isEqualTo(20);
        assertThat(rejected).isEqualTo(16);
        assertThat(recordedDenials()).isEqualTo(16);
    }

    @Test
    void noLoginAndWrongPasswordAreUnauthorizedOnEveryEndpoint() throws Exception
    {
        for (SecuredEndpoint endpoint : SecuredEndpoint.all())
        {
            int withoutLogin = mockMvc.perform(endpoint.validRequest("P1"))
                .andReturn().getResponse().getStatus();
            int wrongPassword = mockMvc.perform(endpoint.validRequest("P1").header("Authorization", basic("a-manager", "wrong")))
                .andReturn().getResponse().getStatus();

            assertThat(withoutLogin).isEqualTo(UNAUTHORIZED);
            assertThat(wrongPassword).isEqualTo(UNAUTHORIZED);
        }
    }

    @Test
    void theApplicationCannotDeleteARecordedDenial()
    {
        // The database role of the app has no DELETE right on this table (V3)
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update("DELETE FROM access_denials"))
            .isInstanceOf(DataAccessException.class);
    }

    @Test
    void theApplicationCannotDeleteALoggedDecision()
    {
        // The database role of the app has no DELETE right on this table (V4)
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update("DELETE FROM decisions"))
            .isInstanceOf(DataAccessException.class)
            .hasStackTraceContaining("permission denied");
    }

    @Test
    void theApplicationCannotUpdateALoggedDecision()
    {
        // The database role of the app has no UPDATE right on this table (V4)
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update("UPDATE decisions SET decision = 'ALLOW'"))
            .isInstanceOf(DataAccessException.class)
            .hasStackTraceContaining("permission denied");
    }

    private int attempt(SecuredEndpoint endpoint, String firm, Role role) throws Exception
    {
        String portfolioId = "a".equals(firm) ? "P1" : "B1";
        String username = firm + "-" + usernameSuffix(role);
        return mockMvc.perform(endpoint.validRequest(portfolioId, loggedDecision(firm)).header("Authorization", basic(username)))
            .andReturn().getResponse().getStatus();
    }

    private static String usernameSuffix(Role role)
    {
        if (role == Role.PORTFOLIO_MANAGER)
        {
            return "manager";
        }
        if (role == Role.COMPLIANCE_OFFICER)
        {
            return "officer";
        }
        return "auditor";
    }

    // The first logged decision of a firm (the order checks come first in the list of endpoints)
    private long loggedDecision(String firm)
    {
        return jdbc.queryForObject(
            "SELECT coalesce(min(decision_id), 0) FROM decisions WHERE tenant_id = ?", Long.class, "firm-" + firm);
    }

    private int recordedDenials()
    {
        return jdbc.queryForObject("SELECT count(*) FROM access_denials", Integer.class);
    }
}
