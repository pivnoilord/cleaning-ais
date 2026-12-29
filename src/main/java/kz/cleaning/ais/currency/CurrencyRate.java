package kz.cleaning.ais.currency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kz.cleaning.ais.user.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "currency_rates")
public class CurrencyRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "currency_code", nullable = false)
    private Currency currency;

    @Column(name = "kzt_per_unit", nullable = false, precision = 20, scale = 8)
    private BigDecimal kztPerUnit;

    @Column(name = "effective_at", nullable = false)
    private LocalDateTime effectiveAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by", nullable = false)
    private User changedBy;

    protected CurrencyRate() {
    }

    public CurrencyRate(Currency currency, BigDecimal kztPerUnit, LocalDateTime effectiveAt, User changedBy) {
        this.currency = currency;
        this.kztPerUnit = kztPerUnit;
        this.effectiveAt = effectiveAt;
        this.changedBy = changedBy;
    }

    public Long getId() {
        return id;
    }

    public Currency getCurrency() {
        return currency;
    }

    public BigDecimal getKztPerUnit() {
        return kztPerUnit;
    }

    public LocalDateTime getEffectiveAt() {
        return effectiveAt;
    }

    public User getChangedBy() {
        return changedBy;
    }
}
