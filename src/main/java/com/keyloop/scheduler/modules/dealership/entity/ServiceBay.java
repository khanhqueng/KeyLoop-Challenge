package com.keyloop.scheduler.modules.dealership.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "service_bays")
@Getter
@Setter
@NoArgsConstructor
public class ServiceBay {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealership_id", nullable = false)
    @JsonIgnore
    private Dealership dealership;

    @Column(nullable = false, length = 100)
    private String name;
}
