package com.shiel.campaignapi.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Event.EventStatus;

public interface EventRepository extends JpaRepository<Event, String>, JpaSpecificationExecutor<Event> {

	/** Takes seats in one statement, so two bookings at once cannot share the last seat. Returns 0 when too few are left. */
	@Modifying
	@Query("update event e set e.seatsBooked = e.seatsBooked + :count where e.eventId = :eventId and e.seatsBooked + :count <= e.seats")
	int takeSeats(@Param("eventId") Long eventId, @Param("count") int count);

	@Modifying
	@Query("update event e set e.seatsBooked = e.seatsBooked - 1 where e.eventId = :eventId and e.seatsBooked > 0")
	int releaseSeat(@Param("eventId") Long eventId);

	List<Event> findByStartDateGreaterThanEqualAndStartDateLessThan(Date from, Date until);

	boolean existsByTitle(String title);

	boolean existsById(String id);
	 List<Event> findByEndDateBeforeAndStatusNot(Date now, EventStatus status);
}
