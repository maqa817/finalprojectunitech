package org.unitech.msaccount.domain.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.unitech.msaccount.domain.entity.ProcessedOperation;

@Repository
public interface ProcessedOperationRepository extends JpaRepository<ProcessedOperation, String> {
}
