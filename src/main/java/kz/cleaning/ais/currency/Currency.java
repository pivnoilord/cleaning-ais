package kz.cleaning.ais.currency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "currencies")
public class Currency {

    @Id
    @Column(length = 3)
    private String code;

    @Column(nullable = false, length = 8)
    private String symbol;

    @Column(nullable = false, length = 32)
    private String name;

    @Column(name = "is_base", nullable = false)
    private boolean base;

    protected Currency() {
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
}
