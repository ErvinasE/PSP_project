package lt.vilniustech.psp.compliance_checker.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RuleSettingsTest {

    @Test
    void warningEqualToTheLimitIsAccepted()
    {
        assertThatCode(() -> new RuleSettings(new BasisPoints(1000), new BasisPoints(1000)))
            .doesNotThrowAnyException();
    }

    @Test
    void warningAboveTheLimitIsRejected()
    {
        assertThatThrownBy(() -> new RuleSettings(new BasisPoints(900), new BasisPoints(901)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void limitOfZeroOrAboveOneHundredPercentIsRejected()
    {
        assertThatThrownBy(() -> new RuleSettings(new BasisPoints(0), new BasisPoints(0)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RuleSettings(new BasisPoints(10_001), new BasisPoints(900)))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
