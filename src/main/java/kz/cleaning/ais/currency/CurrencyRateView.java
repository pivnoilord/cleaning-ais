package kz.cleaning.ais.currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CurrencyRateView {
    private Long id;
    private String currencyCode;
    private BigDecimal kztPerUnit;
    private LocalDateTime effectiveAt;
    private String changedByLogin;

    public CurrencyRateView(Long id, String currencyCode, BigDecimal kztPerUnit,
                            LocalDateTime effectiveAt, String changedByLogin) {
        this.id = id;
        this.currencyCode = currencyCode;
        this.kztPerUnit = kztPerUnit;
        this.effectiveAt = effectiveAt;
        this.changedByLogin = changedByLogin;
    }

    public Long getId() {
        return id;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public BigDecimal getKztPerUnit() {
        return kztPerUnit;
    }

    public LocalDateTime getEffectiveAt() {
        return effectiveAt;
    }

    public String getChangedByLogin() {
        return changedByLogin;
    }
}
