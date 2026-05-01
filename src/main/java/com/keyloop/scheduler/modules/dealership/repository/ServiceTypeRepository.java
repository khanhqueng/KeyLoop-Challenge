package com.keyloop.scheduler.modules.dealership.repository;

import com.keyloop.scheduler.modules.dealership.entity.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceTypeRepository extends JpaRepository<ServiceType, Long> {
}
