package kz.cleaning.ais.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "cleaning_objects")
public class CleaningObject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private Contract contract;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 300)
    private String address;

    @Column(name = "area_sqm", precision = 10, scale = 2)
    private BigDecimal areaSqm;

    @Column(name = "exit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal exitPrice;

    @Column(name = "price_currency", nullable = false, length = 3)
    private String priceCurrency;

    public String getPriceCurrency() { return priceCurrency; }

    protected CleaningObject() {
    }

    public CleaningObject(Contract contract, String name, String address, BigDecimal areaSqm, BigDecimal exitPrice) {
        this.contract = contract;
        this.name = name;
        this.address = address;
        this.areaSqm = areaSqm;
        this.exitPrice = exitPrice;
        this.priceCurrency = contract.getCurrency().getCode();
    }

    public Long getId() {
        return id;
    }

    public Contract getContract() {
        return contract;
    }

    public void setContract(Contract contract) {
        this.contract = contract;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public BigDecimal getAreaSqm() {
        return areaSqm;
    }

    public void setAreaSqm(BigDecimal areaSqm) {
        this.areaSqm = areaSqm;
    }

    public BigDecimal getExitPrice() {
        return exitPrice;
    }

    public void setExitPrice(BigDecimal exitPrice) {
        this.exitPrice = exitPrice;
        this.priceCurrency = contract.getCurrency().getCode();
    }
}
