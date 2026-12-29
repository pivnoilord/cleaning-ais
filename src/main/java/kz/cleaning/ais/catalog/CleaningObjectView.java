package kz.cleaning.ais.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class CleaningObjectView {
    private Long id;
    private String name;
    private String address;
    private BigDecimal areaSqm;
    private Long contractId;
    private String contractNumber;
    private LocalDate contractStartsOn;
    private LocalDate contractEndsOn;
    private Long clientId;
    private String clientName;
    private String clientPhone;
    private String clientEmail;
    private String currencyCode;
    private String currencySymbol;
    private BigDecimal exitPrice;
    private boolean rateSet;
    private BigDecimal kztPerUnit;
    private BigDecimal kztEquivalent;
    private String rateNote;
    private LocalDateTime rateEffectiveAt;

    public CleaningObjectView(Long id, String name, String address, BigDecimal areaSqm,
                              Long contractId, String contractNumber,
                              LocalDate contractStartsOn, LocalDate contractEndsOn,
                              Long clientId, String clientName, String clientPhone, String clientEmail,
                              String currencyCode, String currencySymbol, BigDecimal exitPrice,
                              boolean rateSet, BigDecimal kztPerUnit, BigDecimal kztEquivalent,
                              String rateNote, LocalDateTime rateEffectiveAt) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.areaSqm = areaSqm;
        this.contractId = contractId;
        this.contractNumber = contractNumber;
        this.contractStartsOn = contractStartsOn;
        this.contractEndsOn = contractEndsOn;
        this.clientId = clientId;
        this.clientName = clientName;
        this.clientPhone = clientPhone;
        this.clientEmail = clientEmail;
        this.currencyCode = currencyCode;
        this.currencySymbol = currencySymbol;
        this.exitPrice = exitPrice;
        this.rateSet = rateSet;
        this.kztPerUnit = kztPerUnit;
        this.kztEquivalent = kztEquivalent;
        this.rateNote = rateNote;
        this.rateEffectiveAt = rateEffectiveAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public BigDecimal getAreaSqm() {
        return areaSqm;
    }

    public Long getContractId() {
        return contractId;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public LocalDate getContractStartsOn() {
        return contractStartsOn;
    }

    public LocalDate getContractEndsOn() {
        return contractEndsOn;
    }

    public Long getClientId() {
        return clientId;
    }

    public String getClientName() {
        return clientName;
    }

    public String getClientPhone() {
        return clientPhone;
    }

    public String getClientEmail() {
        return clientEmail;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public String getCurrencySymbol() {
        return currencySymbol;
    }

    public BigDecimal getExitPrice() {
        return exitPrice;
    }

    public boolean isRateSet() {
        return rateSet;
    }

    public BigDecimal getKztPerUnit() {
        return kztPerUnit;
    }

    public BigDecimal getKztEquivalent() {
        return kztEquivalent;
    }

    public String getRateNote() {
        return rateNote;
    }

    public LocalDateTime getRateEffectiveAt() {
        return rateEffectiveAt;
    }
}
