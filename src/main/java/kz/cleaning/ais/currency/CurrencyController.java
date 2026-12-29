package kz.cleaning.ais.currency;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/currencies")
public class CurrencyController {

    private final CurrencyService currencyService;

    public CurrencyController(CurrencyService currencyService) {
        this.currencyService = currencyService;
    }

    @GetMapping
    public List<CurrencyView> list() {
        return currencyService.listCurrencies();
    }

    @GetMapping("/{code}/history")
    public List<CurrencyRateView> history(@PathVariable String code) {
        return currencyService.history(code);
    }

    @PostMapping(value = "/{code}/rates", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CurrencyRateView> setRateJson(@PathVariable String code,
                                                        @Valid @RequestBody SetRateRequest body,
                                                        Authentication authentication) {
        CurrencyRateView result = currencyService.setRate(code, body.getKztPerUnit(), authentication.getName());
        return ResponseEntity.ok(result);
    }

    @PostMapping(value = "/{code}/rates", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<CurrencyRateView> setRateForm(@PathVariable String code,
                                                        @RequestParam(name = "kztPerUnit", required = false) BigDecimal kztPerUnit,
                                                        Authentication authentication) {
        CurrencyRateView result = currencyService.setRate(code, kztPerUnit, authentication.getName());
        return ResponseEntity.ok(result);
    }
}
