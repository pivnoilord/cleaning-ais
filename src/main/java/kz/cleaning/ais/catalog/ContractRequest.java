package kz.cleaning.ais.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class ContractRequest {

    @NotNull(message = "Клиент обязателен")
    private Long clientId;

    @NotBlank(message = "Номер договора обязателен")
    @Size(max = 64, message = "Номер договора не длиннее 64 символов")
    private String number;

    @NotBlank(message = "Валюта договора обязательна")
    private String currencyCode;

    @NotNull(message = "Дата начала обязательна")
    private LocalDate startsOn;

    @NotNull(message = "Дата окончания обязательна")
    private LocalDate endsOn;

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public void setStartsOn(LocalDate startsOn) {
        this.startsOn = startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public void setEndsOn(LocalDate endsOn) {
        this.endsOn = endsOn;
    }
}
