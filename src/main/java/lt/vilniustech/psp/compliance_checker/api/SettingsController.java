package lt.vilniustech.psp.compliance_checker.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lt.vilniustech.psp.compliance_checker.api.request.SettingsBody;
import lt.vilniustech.psp.compliance_checker.domain.BasisPoints;
import lt.vilniustech.psp.compliance_checker.domain.RuleSettings;
import lt.vilniustech.psp.compliance_checker.persistence.SettingsRepository;
import lt.vilniustech.psp.compliance_checker.security.AccessGuard;
import lt.vilniustech.psp.compliance_checker.security.Action;
import lt.vilniustech.psp.compliance_checker.security.User;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** A firm's own issuer limit: every role may read it, only the compliance officer may change it. */
@RestController
public class SettingsController {

    private final AccessGuard guard;
    private final SettingsRepository settings;

    public SettingsController(AccessGuard guard, SettingsRepository settings)
    {
        this.guard = guard;
        this.settings = settings;
    }

    @GetMapping("/settings/issuer-limit")
    public SettingsBody read(HttpServletRequest http)
    {
        User user = guard.require(http.getHeader("Authorization"), Action.READ_SETTINGS);
        RuleSettings current = settings.load(user.tenantId());
        return new SettingsBody(current.issuerLimit().value(), current.issuerWarning().value());
    }

    @PutMapping("/settings/issuer-limit")
    public SettingsBody change(@Valid @RequestBody SettingsBody request, HttpServletRequest http)
    {
        User user = guard.require(http.getHeader("Authorization"), Action.CHANGE_SETTINGS);
        if (request.getWarningBp() > request.getLimitBp())
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        RuleSettings changed = new RuleSettings(
            new BasisPoints(request.getLimitBp()), new BasisPoints(request.getWarningBp()));
        settings.update(user.tenantId(), changed);
        return request;
    }
}
