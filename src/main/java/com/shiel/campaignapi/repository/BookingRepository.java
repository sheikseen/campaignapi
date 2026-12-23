package com.shiel.campaignapi.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.User;

import jakarta.persistence.LockModeType;

public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {

	/** Booking value per day. Cancelled and rejected bookings are left out. */
	@Query("""
			select cast(b.bookingDate as LocalDate), sum(b.totalAmount), count(b)
			from Booking b
			where b.bookingDate >= :from and b.bookingDate < :until and b.bookingStatus not in :excluded
			group by cast(b.bookingDate as LocalDate)
			order by cast(b.bookingDate as LocalDate)""")
	List<Object[]> sumByDay(@Param("from") LocalDateTime from, @Param("until") LocalDateTime until,
			@Param("excluded") List<Booking.BookingStatus> excluded);

	/** Makes two managers who check in the same family wait for each other, so no payment is overwritten. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from Booking b where b.bookingId = :bookingId")
	Optional<Booking> findForUpdate(@Param("bookingId") Long bookingId);

	/** Locks the booking of this family member, for the same reason. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from Booking b where b.bookingId = (select d.bookingId.bookingId from Dependent d where d.dependentId = :dependentId)")
	Optional<Booking> findForUpdateByDependent(@Param("dependentId") Long dependentId);

	List<Booking> findByEventId(Event eventId);

	Optional<Booking> findByBookingId(Long bookingId);

	List<Booking> findByUserId(User userId);

	List<Booking> findByUserIdIn(List<User> users);

	Optional<Booking> findByUserIdAndEventId(User userId, Event eventId);

	List<Booking> findByEventIdAndBookingStatusIn(Event  eventId, List<Booking.BookingStatus> statuses);

	boolean existsByUserIdAndEventId(User userId, Event eventId);
	
    Optional<Booking> findTopByEventIdOrderByBookingNoDesc(Event eventId);

}
