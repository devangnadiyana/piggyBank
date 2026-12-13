package uk.piggybank.transport;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TravelPlanRepository extends JpaRepository<TravelPlan, UUID> {
}
