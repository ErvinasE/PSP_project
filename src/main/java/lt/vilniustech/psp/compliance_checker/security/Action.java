package lt.vilniustech.psp.compliance_checker.security;

/** Everything the API lets somebody do. A new endpoint needs one of these. */
public enum Action {
    READ_PROFILE,
    CHECK_ORDER,
    READ_SETTINGS,
    CHANGE_SETTINGS,
    READ_DECISION_LOG
}
