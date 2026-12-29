package kz.cleaning.ais.shift; import java.math.BigDecimal; import java.time.LocalDateTime; import java.util.List;
public record ShiftView(Long id,Long objectId,String objectName,LocalDateTime startsAt,LocalDateTime endsAt,BigDecimal exitPriceKzt,List<WorkerView> workers){ public record WorkerView(Long id,Long userId,String login,String fullName,BigDecimal hourlyRateSnapshot){} }
