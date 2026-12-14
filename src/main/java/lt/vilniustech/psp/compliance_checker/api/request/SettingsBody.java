package lt.vilniustech.psp.compliance_checker.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * The JSON of /settings/issuer-limit, used both ways. There is deliberately no tenant field:
 * a firm can only ever read or change its own settings.
 */
public class SettingsBody {

    @JsonProperty("limit_bp")
    @NotNull
    @Min(1)
    @Max(10_000)
    private Integer limitBp;

    @JsonProperty("warning_bp")
    @NotNull
    @Min(0)
    @Max(10_000)
    private Integer warningBp;

    /** Used by Jackson when it reads a request. */
    public SettingsBody()
    {
    }

    public SettingsBody(int limitBp, int warningBp)
    {
        this.limitBp = limitBp;
        this.warningBp = warningBp;
    }

    public Integer getLimitBp()
    {
        return limitBp;
    }

    public Integer getWarningBp()
    {
        return warningBp;
    }
}
