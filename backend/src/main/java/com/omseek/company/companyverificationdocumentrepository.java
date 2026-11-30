package com.omseek.company;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface companyverificationdocumentrepository extends JpaRepository<companyverificationdocument, UUID> {
    List<companyverificationdocument> findByCompanyId(UUID companyId);
}