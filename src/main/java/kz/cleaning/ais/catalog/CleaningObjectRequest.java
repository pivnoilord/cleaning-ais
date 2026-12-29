package kz.cleaning.ais.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class CleaningObjectRequest {

    @NotNull(message = "Договор обязателен")
    private Long contractId;

    @NotBlank(message = "Название объекта обязательно")
    @Size(max = 200, message = "Название объекта не длиннее 200 символов")
    private String name;

    @NotBlank(message = "Адрес объекта обязателен")
    @Size(max = 300, message = "Адрес не длиннее 300 символов")
    private String address;

    @DecimalMin(value = "0", inclusive = false, message = "Площадь должна быть больше нуля")
    @Digits(integer = 8, fraction = 2, message = "Площадь: не более 2 знаков после запятой и 8 цифр целой части")
    private BigDecimal areaSqm;

    @NotNull(message = "Цена выхода обязательна")
    @DecimalMin(value = "0", inclusive = false, message = "Цена выхода должна быть больше нуля")
    @Digits(integer = 12, fraction = 2, message = "Цена выхода: не более 2 знаков после запятой и 12 цифр целой части")
    private BigDecimal exitPrice;

    public Long getContractId() {
        return contractId;
    }

    public void setContractId(Long contractId) {
        this.contractId = contractId;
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
    }
}
