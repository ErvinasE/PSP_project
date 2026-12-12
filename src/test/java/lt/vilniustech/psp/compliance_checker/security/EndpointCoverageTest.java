package lt.vilniustech.psp.compliance_checker.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lt.vilniustech.psp.compliance_checker.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Asks Spring which endpoints exist. A new endpoint that is not in SecuredEndpoint fails the build,
 * so it cannot be added without security tests.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class EndpointCoverageTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping router;

    @Test
    void everyEndpointOfTheApplicationIsInTheSecurityTests()
    {
        List<String> tested = new ArrayList<>();
        for (SecuredEndpoint endpoint : SecuredEndpoint.all())
        {
            tested.add(endpoint.method.name() + " " + endpoint.path);
        }

        assertThat(endpointsOfTheApplication()).containsExactlyInAnyOrderElementsOf(tested);
    }

    private List<String> endpointsOfTheApplication()
    {
        List<String> found = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : router.getHandlerMethods().entrySet())
        {
            // Only our own controllers; Spring's built-in error page is not part of the API
            String controller = entry.getValue().getBeanType().getName();
            if (!controller.startsWith("lt.vilniustech.psp"))
            {
                continue;
            }
            for (String path : entry.getKey().getPatternValues())
            {
                for (RequestMethod method : entry.getKey().getMethodsCondition().getMethods())
                {
                    found.add(method.name() + " " + path);
                }
            }
        }
        return found;
    }
}
