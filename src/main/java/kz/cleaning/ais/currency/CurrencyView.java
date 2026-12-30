package kz.cleaning.ais.currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CurrencyView {
    private String code;
    private String symbol;
    private String name;
    private boolean base;
    private BigDecimal currentRubPerUnit;
    private boolean rateSet;
    private LocalDateTime effectiveAt;

    public CurrencyView(String code, String symbol, String name, boolean base,
                        BigDecimal currentRubPerUnit, boolean rateSet, LocalDateTime effectiveAt) {
        this.code = code;
        this.symbol = symbol;
        this.name = name;
        this.base = base;
        this.currentRubPerUnit = currentRubPerUnit;
        this.rateSet = rateSet;
        this.effectiveAt = effectiveAt;
    }

    public String getCode() {
        return code;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getName() {
        return name;
    }

    public boolean isBase() {
        return base;
    }

    public BigDecimal getCurrentRubPerUnit() {
        return currentRubPerUnit;
    }

    public boolean isRateSet() {
        return rateSet;
    }

    public LocalDateTime getEffectiveAt() {
        return effectiveAt;
    }
}
