package com.keyloop.scheduler.modules.dealership.repository;

import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ServiceBayRepository extends JpaRepository<ServiceBay, Long> {

    List<ServiceBay> findByDealershipId(Long dealershipId);

    @Query("SELECT sb FROM ServiceBay sb WHERE sb.dealership.id = :dealershipId " +
            "AND sb.id NOT IN (" +
            "  SELECT bs.bayId FROM BaySlot bs " +
            "  WHERE bs.slotDate = :date AND bs.slotTime IN :slots" +
            ")")
    List<ServiceBay> findAvailableBays(
            @Param("dealershipId") Long dealershipId,
            @Param("date") LocalDate date,
            @Param("slots") List<LocalTime> slots);
}
