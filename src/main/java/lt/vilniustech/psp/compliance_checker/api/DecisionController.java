package lt.vilniustech.psp.compliance_checker.api;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import lt.vilniustech.psp.compliance_checker.persistence.DecisionRepository;
import lt.vilniustech.psp.compliance_checker.security.AccessGuard;
import lt.vilniustech.psp.compliance_checker.security.Action;
import lt.vilniustech.psp.compliance_checker.security.User;

/** Reading the decision log. Only the auditor may. */
@RestController
public class DecisionController {

    private final AccessGuard guard;
    private final DecisionRepository decisions;

    public DecisionController(AccessGuard guard, DecisionRepository decisions)
    {
        this.guard = guard;
        this.decisions = decisions;
    }

    @GetMapping("/decisions")
    public List<Map<String, Object>> list(HttpServletRequest http)
    {
        User user = guard.require(http.getHeader("Authorization"), Action.READ_DECISION_LOG);
        return decisions.findAll(user.tenantId());
    }

    @GetMapping("/decisions/{id}")
    public Map<String, Object> one(@PathVariable("id") long id, HttpServletRequest http)
    {
        User user = guard.require(http.getHeader("Authorization"), Action.READ_DECISION_LOG);
        List<Map<String, Object>> found = decisions.findById(user.tenantId(), id);
        // Another firm's record is "not found", the same as one that does not exist
        if (found.isEmpty())
        {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return found.get(0);
    }
}
