package lt.vilniustech.psp.compliance_checker.config;

import java.util.List;
import lt.vilniustech.psp.compliance_checker.domain.ComplianceEngine;
import lt.vilniustech.psp.compliance_checker.domain.ComplianceRule;
import lt.vilniustech.psp.compliance_checker.domain.DataCompletenessCheck;
import lt.vilniustech.psp.compliance_checker.domain.DecisionCombiner;
import lt.vilniustech.psp.compliance_checker.domain.IssuerConcentrationRule;
import lt.vilniustech.psp.compliance_checker.domain.RuleSettings;
import org.springframework.stereotype.Component;

/**
 * Builds a ComplianceEngine with one firm's limits. This is the only place that knows which
 * rules exist; the engine and the rule classes do not know that firms have different settings.
 */
@Component
public class ComplianceEngineFactory {

    public ComplianceEngine create(RuleSettings settings)
    {
        ComplianceRule issuerRule =
            new IssuerConcentrationRule(settings.issuerLimit(), settings.issuerWarning());
        return new ComplianceEngine(new DataCompletenessCheck(), List.of(issuerRule), new DecisionCombiner());
    }
}
