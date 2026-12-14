package lt.vilniustech.psp.compliance_checker.security;

/** Who is calling: the user, the firm (tenant) they belong to, and their role. */
public final class User {

    private final String tenantId;
    private final String userId;
    private final Role role;

    public User(String tenantId, String userId, Role role)
    {
        this.tenantId = tenantId;
        this.userId = userId;
        this.role = role;
    }

    public String tenantId()
    {
        return tenantId;
    }

    public String userId()
    {
        return userId;
    }

    public Role role()
    {
        return role;
    }
}
