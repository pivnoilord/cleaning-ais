package kz.cleaning.ais.currency;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class SetRateRequest {

    @NotNull(message = "Курс обязателен")
    @DecimalMin(value = "0.00000001", inclusive = true, message = "Курс должен быть больше нуля")
    private BigDecimal kztPerUnit;

    public BigDecimal getKztPerUnit() {
        return kztPerUnit;
    }

    public void setKztPerUnit(BigDecimal kztPerUnit) {
        this.kztPerUnit = kztPerUnit;
    }
}
