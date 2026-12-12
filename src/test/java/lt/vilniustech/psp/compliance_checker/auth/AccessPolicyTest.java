package lt.vilniustech.psp.compliance_checker.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AccessPolicyTest {

    @Test
    void onlyThePortfolioManagerMayCheckOrders()
    {
        assertThat(AccessPolicy.isAllowed(Role.PORTFOLIO_MANAGER, Action.CHECK_ORDER)).isTrue();
        assertThat(AccessPolicy.isAllowed(Role.COMPLIANCE_OFFICER, Action.CHECK_ORDER)).isFalse();
        assertThat(AccessPolicy.isAllowed(Role.AUDITOR, Action.CHECK_ORDER)).isFalse();
    }

    @Test
    void onlyTheComplianceOfficerMayChangeSettings()
    {
        assertThat(AccessPolicy.isAllowed(Role.COMPLIANCE_OFFICER, Action.CHANGE_SETTINGS)).isTrue();
        assertThat(AccessPolicy.isAllowed(Role.PORTFOLIO_MANAGER, Action.CHANGE_SETTINGS)).isFalse();
        assertThat(AccessPolicy.isAllowed(Role.AUDITOR, Action.CHANGE_SETTINGS)).isFalse();
    }

    @Test
    void everyRoleMayReadSettings()
    {
        for (Role role : Role.values())
        {
            assertThat(AccessPolicy.isAllowed(role, Action.READ_SETTINGS)).isTrue();
        }
    }
}
