package lt.vilniustech.psp.compliance_checker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static lt.vilniustech.psp.compliance_checker.TestLogins.basic;

import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;

/** Every checked order is logged, and only its own firm's auditor can read it. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DecisionLogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void aBlockedOrderIsLoggedAndTheAuditorReadsItByItsNumber() throws Exception
    {
        submitBlockedOrderOfFirmA();

        mockMvc.perform(get("/decisions/{id}", newestId()).header("Authorization", basic("a-auditor")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("BLOCK"))
            .andExpect(jsonPath("$.submitted_by").value("a-manager"))
            .andExpect(jsonPath("$.quantity").value(20000));
        mockMvc.perform(get("/decisions").header("Authorization", basic("a-auditor")))
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void anotherFirmsAuditorSeesNothing() throws Exception
    {
        submitBlockedOrderOfFirmA();

        mockMvc.perform(get("/decisions/{id}", newestId()).header("Authorization", basic("b-auditor")))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/decisions").header("Authorization", basic("b-auditor")))
            .andExpect(jsonPath("$.length()").value(0));
    }

    private void submitBlockedOrderOfFirmA() throws Exception
    {
        mockMvc.perform(post("/orders/check")
                .header("Authorization", basic("a-manager"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"portfolio_id\": \"P1\", \"instrument\": \"X-EQ\","
                    + " \"trade_type\": \"BUY\", \"quantity\": 20000}"))
            .andExpect(jsonPath("$.decision").value("BLOCK"));
    }

    private long newestId()
    {
        return jdbc.queryForObject("SELECT max(decision_id) FROM decisions", Long.class);
    }
}
