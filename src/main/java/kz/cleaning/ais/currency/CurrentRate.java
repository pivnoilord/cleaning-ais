package kz.cleaning.ais.currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CurrentRate(boolean rateSet, BigDecimal rubPerUnit, LocalDateTime effectiveAt) {
}
