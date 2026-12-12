package lt.vilniustech.psp.compliance_checker.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import lt.vilniustech.psp.compliance_checker.auth.ApiKeyHasher;
import lt.vilniustech.psp.compliance_checker.auth.Role;
import lt.vilniustech.psp.compliance_checker.auth.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Looks up the seeded users (V3) through a real PostgreSQL. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UserRepositoryIntegrationTest {

    @Autowired
    private UserRepository users;

    @Test
    void keyFindsTheUserTheFirmAndTheRole()
    {
        User user = users.findByApiKey("demo-key-b-officer").orElseThrow();

        assertThat(user.tenantId()).isEqualTo("firm-b");
        assertThat(user.userId()).isEqualTo("b-officer");
        assertThat(user.role()).isEqualTo(Role.COMPLIANCE_OFFICER);
    }

    @Test
    void unknownKeyFindsNobody()
    {
        assertThat(users.findByApiKey("not-a-real-key")).isEmpty();
    }

    @Test
    void missingKeyFindsNobody()
    {
        // A request without the X-API-Key header arrives here as null
        assertThat(users.findByApiKey(null)).isEmpty();
    }

    @Test
    void theStoredHashIsNotAValidKey()
    {
        // A stolen users table holds this hash. Sent as a key, it is hashed again and matches nothing.
        Optional<User> user = users.findByApiKey(ApiKeyHasher.hash("demo-key-a-manager"));

        assertThat(user).isEmpty();
    }
}
