package lt.vilniustech.psp.compliance_checker.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static lt.vilniustech.psp.compliance_checker.TestLogins.basic;

import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * SEC-1, tenant isolation: one firm's users send the other firm's identifiers.
 * Every attempt must be rejected or must touch only the caller's own data.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TenantIsolationSecurityTest {

    private static final int NOT_FOUND = 404;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anotherFirmsPortfolioIsNotFoundAndNothingIsReturned() throws Exception
    {
        assertRejected("a-manager", "B1");
        assertRejected("a-manager", "B2");
        assertRejected("b-manager", "P1");
    }

    @Test
    void namingAnotherTenantInABodyChangesOnlyTheCallersFirm() throws Exception
    {
        mockMvc.perform(put("/settings/issuer-limit")
                .header("Authorization", basic("a-officer"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tenant_id\": \"firm-b\", \"limit_bp\": 500, \"warning_bp\": 400}"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/settings/issuer-limit").header("Authorization", basic("b-officer")))
            .andExpect(jsonPath("$.limit_bp").value(1000));
        mockMvc.perform(get("/settings/issuer-limit").header("Authorization", basic("a-officer")))
            .andExpect(jsonPath("$.limit_bp").value(500));
    }

    @Test
    void namingAnotherTenantInTheAddressStillReadsTheCallersFirm() throws Exception
    {
        mockMvc.perform(put("/settings/issuer-limit")
                .header("Authorization", basic("b-officer"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"limit_bp\": 500, \"warning_bp\": 400}"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/settings/issuer-limit?tenant_id=firm-b").header("Authorization", basic("a-auditor")))
            .andExpect(jsonPath("$.limit_bp").value(1000));
    }

    private void assertRejected(String username, String portfolioOfOtherFirm) throws Exception
    {
        SecuredEndpoint orderCheck = SecuredEndpoint.orderCheck();

        MockHttpServletResponse response = mockMvc
            .perform(orderCheck.validRequest(portfolioOfOtherFirm).header("Authorization", basic(username)))
            .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(NOT_FOUND);
        assertThat(response.getContentAsString()).isEmpty();
    }
}
