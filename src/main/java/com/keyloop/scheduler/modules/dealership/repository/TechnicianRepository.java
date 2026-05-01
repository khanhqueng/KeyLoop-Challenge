package com.keyloop.scheduler.modules.dealership.repository;

import com.keyloop.scheduler.modules.dealership.entity.Technician;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface TechnicianRepository extends JpaRepository<Technician, Long> {

    List<Technician> findByDealershipId(Long dealershipId);

    @Query("SELECT t FROM Technician t " +
            "JOIN t.skills ts " +
            "WHERE t.dealership.id = :dealershipId " +
            "AND ts.id IN :requiredSkillIds " +
            "AND t.id NOT IN (" +
            "  SELECT tslt.technicianId FROM TechnicianSlot tslt " +
            "  WHERE tslt.slotDate = :date AND tslt.slotTime IN :slots" +
            ") " +
            "GROUP BY t.id " +
            "HAVING COUNT(DISTINCT ts.id) = :skillCount")
    List<Technician> findQualifiedAvailableTechnicians(
            @Param("dealershipId") Long dealershipId,
            @Param("requiredSkillIds") List<Long> requiredSkillIds,
            @Param("skillCount") long skillCount,
            @Param("date") LocalDate date,
            @Param("slots") List<LocalTime> slots);
}
