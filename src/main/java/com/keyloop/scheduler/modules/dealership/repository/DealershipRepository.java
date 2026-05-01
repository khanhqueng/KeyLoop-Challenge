package com.keyloop.scheduler.modules.dealership.repository;

import com.keyloop.scheduler.modules.dealership.entity.Dealership;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DealershipRepository extends JpaRepository<Dealership, Long> {
}
