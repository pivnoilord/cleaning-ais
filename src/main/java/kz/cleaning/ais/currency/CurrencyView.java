package kz.cleaning.ais.currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CurrencyView {
    private String code;
    private String symbol;
    private String name;
    private boolean base;
    private BigDecimal currentKztPerUnit;
    private boolean rateSet;
    private LocalDateTime effectiveAt;

    public CurrencyView(String code, String symbol, String name, boolean base,
                        BigDecimal currentKztPerUnit, boolean rateSet, LocalDateTime effectiveAt) {
        this.code = code;
        this.symbol = symbol;
        this.name = name;
        this.base = base;
        this.currentKztPerUnit = currentKztPerUnit;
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

    public BigDecimal getCurrentKztPerUnit() {
        return currentKztPerUnit;
    }

    public boolean isRateSet() {
        return rateSet;
    }

    public LocalDateTime getEffectiveAt() {
        return effectiveAt;
    }
}
