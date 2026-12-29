package kz.cleaning.ais.catalog;

import java.time.LocalDate;

public class ContractView {
    private Long id;
    private String number;
    private Long clientId;
    private String clientName;
    private String currencyCode;
    private String currencySymbol;
    private LocalDate startsOn;
    private LocalDate endsOn;
    private long objectCount;

    public ContractView(Long id, String number, Long clientId, String clientName,
                        String currencyCode, String currencySymbol,
                        LocalDate startsOn, LocalDate endsOn, long objectCount) {
        this.id = id;
        this.number = number;
        this.clientId = clientId;
        this.clientName = clientName;
        this.currencyCode = currencyCode;
        this.currencySymbol = currencySymbol;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
        this.objectCount = objectCount;
    }

    public Long getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public Long getClientId() {
        return clientId;
    }

    public String getClientName() {
        return clientName;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public String getCurrencySymbol() {
        return currencySymbol;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public long getObjectCount() {
        return objectCount;
    }
}
