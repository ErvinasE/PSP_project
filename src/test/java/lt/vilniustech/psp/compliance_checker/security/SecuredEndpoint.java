package lt.vilniustech.psp.compliance_checker.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.List;
import lt.vilniustech.psp.compliance_checker.security.Role;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The list of endpoints the security tests run against, with the roles that may use each one.
 * The roles are written here from the design, on purpose NOT read from AccessPolicy:
 * otherwise a mistake in AccessPolicy would be copied into the expected result.
 */
final class SecuredEndpoint {

    final HttpMethod method;
    final String path;
    final List<Role> allowedRoles;

    private SecuredEndpoint(HttpMethod method, String path, List<Role> allowedRoles)
    {
        this.method = method;
        this.path = path;
        this.allowedRoles = allowedRoles;
    }

    static List<SecuredEndpoint> all()
    {
        List<Role> everyRole = List.of(Role.PORTFOLIO_MANAGER, Role.COMPLIANCE_OFFICER, Role.AUDITOR);
        return List.of(
            new SecuredEndpoint(HttpMethod.GET, "/me", everyRole),
            new SecuredEndpoint(HttpMethod.POST, "/orders/check", List.of(Role.PORTFOLIO_MANAGER)),
            new SecuredEndpoint(HttpMethod.GET, "/settings/issuer-limit", everyRole),
            new SecuredEndpoint(HttpMethod.PUT, "/settings/issuer-limit", List.of(Role.COMPLIANCE_OFFICER)),
            new SecuredEndpoint(HttpMethod.GET, "/decisions", List.of(Role.AUDITOR)),
            new SecuredEndpoint(HttpMethod.GET, "/decisions/{id}", List.of(Role.AUDITOR)));
    }

    static SecuredEndpoint orderCheck()
    {
        for (SecuredEndpoint endpoint : all())
        {
            if ("/orders/check".equals(endpoint.path))
            {
                return endpoint;
            }
        }
        throw new IllegalStateException("The order check endpoint is not listed");
    }

    /** A valid request for this endpoint, so that only the login decides the answer. */
    MockHttpServletRequestBuilder validRequest(String portfolioId)
    {
        return validRequest(portfolioId, 1);
    }

    MockHttpServletRequestBuilder validRequest(String portfolioId, long decisionId)
    {
        MockHttpServletRequestBuilder builder = request(method, path, decisionId);
        if (method == HttpMethod.POST)
        {
            builder.contentType(MediaType.APPLICATION_JSON).content(
                "{\"portfolio_id\": \"" + portfolioId + "\", \"instrument\": \"X-EQ\","
                    + " \"trade_type\": \"BUY\", \"quantity\": 1}");
        }
        if (method == HttpMethod.PUT)
        {
            builder.contentType(MediaType.APPLICATION_JSON).content("{\"limit_bp\": 1000, \"warning_bp\": 900}");
        }
        return builder;
    }
}
