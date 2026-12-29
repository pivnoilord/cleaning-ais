package kz.cleaning.ais.shift; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ShiftWorkerRepository extends JpaRepository<ShiftWorker,Long>{ List<ShiftWorker> findByWorker_LoginOrderByShift_StartsAt(String login); boolean existsByShift_IdAndWorker_Id(Long s,Long w); List<ShiftWorker> findByShift_Id(Long id); }
