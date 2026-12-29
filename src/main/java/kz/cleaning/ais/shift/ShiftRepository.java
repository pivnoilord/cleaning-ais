package kz.cleaning.ais.shift; import org.springframework.data.jpa.repository.JpaRepository; import java.time.LocalDateTime; import java.util.*;
public interface ShiftRepository extends JpaRepository<Shift,Long>{ List<Shift> findByStartsAtGreaterThanEqualAndEndsAtLessThanEqualOrderByStartsAt(LocalDateTime from,LocalDateTime to); }
