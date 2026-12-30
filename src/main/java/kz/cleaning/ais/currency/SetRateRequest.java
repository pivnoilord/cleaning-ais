package kz.cleaning.ais.currency;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class SetRateRequest {

    @NotNull(message = "Курс обязателен")
    @DecimalMin(value = "0.00000001", inclusive = true, message = "Курс должен быть больше нуля")
    private BigDecimal rubPerUnit;

    public BigDecimal getRubPerUnit() {
        return rubPerUnit;
    }

    public void setRubPerUnit(BigDecimal rubPerUnit) {
        this.rubPerUnit = rubPerUnit;
    }
}
