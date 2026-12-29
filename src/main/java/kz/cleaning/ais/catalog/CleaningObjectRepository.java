package kz.cleaning.ais.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CleaningObjectRepository extends JpaRepository<CleaningObject, Long> {

    long countByContractId(Long contractId);
}
