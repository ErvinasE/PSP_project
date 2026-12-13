package lt.vilniustech.psp.compliance_checker.security;

import static lt.vilniustech.psp.compliance_checker.TestLogins.basic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Signing in: what is accepted, what is refused, and what the database keeps. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class LoginSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theRightPasswordTellsWhoTheUserIs() throws Exception
    {
        mockMvc.perform(get("/me").header("Authorization", basic("b-officer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("b-officer"))
            .andExpect(jsonPath("$.firm").value("firm-b"))
            .andExpect(jsonPath("$.role").value("COMPLIANCE_OFFICER"));
    }

    @Test
    void anotherUsersPasswordIsRefused() throws Exception
    {
        assertUnauthorized(basic("b-officer", "demo-a-officer"));
    }

    @Test
    void theStoredHashIsNotAValidPassword() throws Exception
    {
        // A stolen users table holds this hash. Sent as a password, it is hashed again and matches nothing.
        String hash = jdbc.queryForObject(
            "SELECT password_hash FROM users WHERE user_id = 'a-manager'", String.class);

        assertUnauthorized(basic("a-manager", hash));
    }

    @Test
    void aMalformedHeaderIsRefused() throws Exception
    {
        assertUnauthorized("Basic not-base64!");
        // base64 of "a-manager", with no ':' and no password
        assertUnauthorized("Basic YS1tYW5hZ2Vy");
        assertUnauthorized("Bearer something");
    }

    private void assertUnauthorized(String authorization) throws Exception
    {
        mockMvc.perform(get("/me").header("Authorization", authorization))
            .andExpect(status().isUnauthorized());
    }
}
