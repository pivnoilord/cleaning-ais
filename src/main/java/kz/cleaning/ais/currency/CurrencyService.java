package kz.cleaning.ais.currency;

import kz.cleaning.ais.common.BadRequestException;
import kz.cleaning.ais.common.NotFoundException;
import kz.cleaning.ais.user.User;
import kz.cleaning.ais.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class CurrencyService {

    private static final String BASE_CURRENCY = "KZT";

    private final CurrencyRepository currencyRepository;
    private final CurrencyRateRepository currencyRateRepository;
    private final UserRepository userRepository;

    public CurrencyService(CurrencyRepository currencyRepository,
                           CurrencyRateRepository currencyRateRepository,
                           UserRepository userRepository) {
        this.currencyRepository = currencyRepository;
        this.currencyRateRepository = currencyRateRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CurrencyView> listCurrencies() {
        List<Currency> currencies = currencyRepository.findAll();
        currencies.sort(Comparator.comparingInt(c -> currencyOrder(c.getCode())));
        List<CurrencyView> result = new ArrayList<>();
        for (Currency currency : currencies) {
            result.add(toView(currency));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<CurrencyRateView> history(String code) {
        Currency currency = getCurrencyOrThrow(code);
        List<CurrencyRate> rates = currencyRateRepository.findByCurrencyCodeOrderByEffectiveAtDescIdDesc(currency.getCode());
        List<CurrencyRateView> result = new ArrayList<>();
        for (CurrencyRate rate : rates) {
            result.add(new CurrencyRateView(
                    rate.getId(),
                    currency.getCode(),
                    rate.getKztPerUnit(),
                    rate.getEffectiveAt(),
                    rate.getChangedBy().getLogin()
            ));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public CurrentRate currentRate(String currencyCode) {
        String normalizedCode = normalizeCode(currencyCode);
        Currency currency = getCurrencyOrThrow(normalizedCode);
        if (currency.isBase() || BASE_CURRENCY.equals(currency.getCode())) {
            return new CurrentRate(true, BigDecimal.ONE, null);
        }
        return currencyRateRepository.findTopByCurrencyCodeOrderByEffectiveAtDescIdDesc(currency.getCode())
                .map(rate -> new CurrentRate(true, rate.getKztPerUnit(), rate.getEffectiveAt()))
                .orElseGet(() -> new CurrentRate(false, null, null));
    }

    @Transactional
    public CurrencyRateView setRate(String code, BigDecimal kztPerUnit, String changedByLogin) {
        if (kztPerUnit == null || kztPerUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Курс должен быть больше нуля");
        }

        String normalizedCode = normalizeCode(code);
        if (BASE_CURRENCY.equals(normalizedCode)) {
            throw new BadRequestException("Базовая валюта KZT фиксирована и не изменяется");
        }

        Currency currency = getCurrencyOrThrow(normalizedCode);
        User changedBy = userRepository.findByLogin(changedByLogin)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));

        CurrencyRate rate = new CurrencyRate(currency, kztPerUnit,
                LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS), changedBy);
        CurrencyRate saved = currencyRateRepository.save(rate);
        return new CurrencyRateView(
                saved.getId(),
                currency.getCode(),
                saved.getKztPerUnit(),
                saved.getEffectiveAt(),
                changedBy.getLogin()
        );
    }

    private CurrencyView toView(Currency currency) {
        if (currency.isBase() || BASE_CURRENCY.equals(currency.getCode())) {
            return new CurrencyView(
                    currency.getCode(),
                    currency.getSymbol(),
                    currency.getName(),
                    true,
                    BigDecimal.ONE,
                    true,
                    null
            );
        }
        return currencyRateRepository.findTopByCurrencyCodeOrderByEffectiveAtDescIdDesc(currency.getCode())
                .map(rate -> new CurrencyView(
                        currency.getCode(),
                        currency.getSymbol(),
                        currency.getName(),
                        false,
                        rate.getKztPerUnit(),
                        true,
                        rate.getEffectiveAt()
                ))
                .orElseGet(() -> new CurrencyView(
                        currency.getCode(),
                        currency.getSymbol(),
                        currency.getName(),
                        false,
                        null,
                        false,
                        null
                ));
    }

    private Currency getCurrencyOrThrow(String code) {
        String normalizedCode = normalizeCode(code);
        return currencyRepository.findById(normalizedCode)
                .orElseThrow(() -> new NotFoundException("Валюта не найдена: " + normalizedCode));
    }

    private String normalizeCode(String code) {
        if (code == null) {
            throw new BadRequestException("Код валюты обязателен");
        }
        return code.trim().toUpperCase();
    }

    private int currencyOrder(String code) {
        return switch (code) {
            case "KZT" -> 0;
            case "RUB" -> 1;
            case "USD" -> 2;
            case "EUR" -> 3;
            case "CNY" -> 4;
            default -> 100;
        };
    }
}
