package com.ordexa.backend.repository;

import com.ordexa.backend.entity.TruckEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TruckRepository extends JpaRepository<TruckEntity, UUID> {
    List<TruckEntity> findByFactoryId(UUID factoryId);
}
