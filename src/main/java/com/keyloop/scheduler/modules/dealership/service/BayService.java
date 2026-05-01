package com.keyloop.scheduler.modules.dealership.service;

import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import com.keyloop.scheduler.modules.dealership.repository.ServiceBayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BayService {

    private final ServiceBayRepository serviceBayRepository;

    @Transactional(readOnly = true)
    public List<ServiceBay> findByDealershipId(Long dealershipId) {
        return serviceBayRepository.findByDealershipId(dealershipId);
    }
}
