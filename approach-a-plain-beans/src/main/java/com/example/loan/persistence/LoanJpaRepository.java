package com.example.loan.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanJpaRepository extends JpaRepository<LoanEntity, Long> {

    @Query("select l from LoanEntity l join fetch l.applicant where l.id = :id")
    Optional<LoanEntity> findWithApplicantById(@Param("id") Long id);
}
