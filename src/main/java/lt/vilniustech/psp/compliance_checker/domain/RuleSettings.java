package lt.vilniustech.psp.compliance_checker.domain;

/** One firm's own numbers for the issuer concentration rule. */
public final class RuleSettings {

    private final BasisPoints issuerLimit;
    private final BasisPoints issuerWarning;

    public RuleSettings(BasisPoints issuerLimit, BasisPoints issuerWarning)
    {
        if (issuerLimit.value() == 0 || issuerLimit.value() > BasisPoints.FULL)
        {
            throw new IllegalArgumentException("the limit must be between 1 and 10000 basis points");
        }
        if (issuerWarning.value() > issuerLimit.value())
        {
            throw new IllegalArgumentException("the warning level must not be above the limit");
        }
        this.issuerLimit = issuerLimit;
        this.issuerWarning = issuerWarning;
    }

    public BasisPoints issuerLimit()
    {
        return issuerLimit;
    }

    public BasisPoints issuerWarning()
    {
        return issuerWarning;
    }
}
