package kz.cleaning.ais.currency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CurrencyRateRepository extends JpaRepository<CurrencyRate, Long> {

    Optional<CurrencyRate> findTopByCurrencyCodeOrderByEffectiveAtDescIdDesc(String currencyCode);

    List<CurrencyRate> findByCurrencyCodeOrderByEffectiveAtDescIdDesc(String currencyCode);
}
