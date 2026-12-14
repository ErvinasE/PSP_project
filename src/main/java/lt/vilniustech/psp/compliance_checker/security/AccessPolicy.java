package lt.vilniustech.psp.compliance_checker.security;

/**
 * The one place that says which role may do which action.
 * Deny by default: whatever is not listed here is refused.
 */
public final class AccessPolicy {

    private AccessPolicy()
    {
    }

    public static boolean isAllowed(Role role, Action action)
    {
        switch (role)
        {
            case PORTFOLIO_MANAGER:
                return action == Action.READ_PROFILE || action == Action.CHECK_ORDER || action == Action.READ_SETTINGS;
            case COMPLIANCE_OFFICER:
                return action == Action.READ_PROFILE || action == Action.CHANGE_SETTINGS || action == Action.READ_SETTINGS;
            case AUDITOR:
                return action == Action.READ_PROFILE || action == Action.READ_SETTINGS || action == Action.READ_DECISION_LOG;
            default:
                return false;
        }
    }
}
