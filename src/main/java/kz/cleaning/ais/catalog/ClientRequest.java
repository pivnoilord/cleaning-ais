package kz.cleaning.ais.catalog;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ClientRequest {

    @NotBlank(message = "Имя клиента обязательно")
    @Size(max = 200, message = "Имя клиента не длиннее 200 символов")
    private String name;

    @Size(max = 32, message = "Телефон не длиннее 32 символов")
    private String phone;

    @Email(message = "Некорректный email")
    @Size(max = 120, message = "Email не длиннее 120 символов")
    private String email;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.trim();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = trimToNull(phone);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = trimToNull(email);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
