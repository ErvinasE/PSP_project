package lt.vilniustech.psp.compliance_checker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** One firm's setting changes only that firm's decisions. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FirmSettingsIntegrationTest {

    // BUY 1,000 X-BOND at EUR 1,000 = EUR 1,000,000. Both P1 and B2: 8.5% + 1% = 9.50%
    private static final String ORDER_FOR_A = """
        {"portfolio_id": "P1", "instrument": "X-BOND", "trade_type": "BUY", "quantity": 1000}
        """;
    private static final String ORDER_FOR_B = """
        {"portfolio_id": "B2", "instrument": "X-BOND", "trade_type": "BUY", "quantity": 1000}
        """;
    private static final String LIMIT_9_PERCENT = """
        {"limit_bp": 900, "warning_bp": 800}
        """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sameOrderIsWarnAtOneFirmAndBlockAtTheFirmWithTheLowerLimit() throws Exception
    {
        changeSettings("demo-key-b-officer", LIMIT_9_PERCENT).andExpect(status().isOk());

        check("demo-key-a-manager", ORDER_FOR_A).andExpect(jsonPath("$.decision").value("WARN"));
        check("demo-key-b-manager", ORDER_FOR_B).andExpect(jsonPath("$.decision").value("BLOCK"));
    }

    @Test
    void changeByOneFirmLeavesTheOtherFirmsSettings() throws Exception
    {
        changeSettings("demo-key-b-officer", LIMIT_9_PERCENT).andExpect(status().isOk());

        readSettings("demo-key-a-officer").andExpect(jsonPath("$.limit_bp").value(1000));
        readSettings("demo-key-b-auditor").andExpect(jsonPath("$.limit_bp").value(900));
    }

    @Test
    void warningAboveTheLimitIsABadRequest() throws Exception
    {
        changeSettings("demo-key-a-officer", """
            {"limit_bp": 900, "warning_bp": 901}
            """).andExpect(status().isBadRequest());

        readSettings("demo-key-a-officer").andExpect(jsonPath("$.limit_bp").value(1000));
    }

    @Test
    void limitAboveOneHundredPercentIsABadRequest() throws Exception
    {
        changeSettings("demo-key-a-officer", """
            {"limit_bp": 10001, "warning_bp": 900}
            """).andExpect(status().isBadRequest());
    }

    private ResultActions check(String key, String body) throws Exception
    {
        return mockMvc.perform(post("/orders/check")
            .header("X-API-Key", key).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions changeSettings(String key, String body) throws Exception
    {
        return mockMvc.perform(put("/settings/issuer-limit")
            .header("X-API-Key", key).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions readSettings(String key) throws Exception
    {
        return mockMvc.perform(get("/settings/issuer-limit").header("X-API-Key", key));
    }
}
