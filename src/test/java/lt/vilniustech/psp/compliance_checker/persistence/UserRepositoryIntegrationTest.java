package lt.vilniustech.psp.compliance_checker.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import lt.vilniustech.psp.compliance_checker.security.Role;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Looks up the seeded users (V3, V5) through a real PostgreSQL. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UserRepositoryIntegrationTest {

    @Autowired
    private UserRepository users;

    @Test
    void loginFindsTheUserTheFirmAndTheRole()
    {
        User user = users.findByLogin("b-officer", "demo-b-officer").orElseThrow();

        assertThat(user.tenantId()).isEqualTo("firm-b");
        assertThat(user.userId()).isEqualTo("b-officer");
        assertThat(user.role()).isEqualTo(Role.COMPLIANCE_OFFICER);
    }

    @Test
    void wrongPasswordFindsNobody()
    {
        assertThat(users.findByLogin("b-officer", "demo-b-auditor")).isEmpty();
    }

    @Test
    void unknownUsernameFindsNobody()
    {
        assertThat(users.findByLogin("nobody", "demo-nobody")).isEmpty();
    }
}
