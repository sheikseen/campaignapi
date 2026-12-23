package com.shiel.campaignapi.repository;

import java.util.Collection;
import java.util.Date;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shiel.campaignapi.entity.FollowUp;
import com.shiel.campaignapi.entity.User;

public interface FollowUpRepository extends JpaRepository<FollowUp, Integer> {

	/** The end of the last event a member booked. A future booking counts too, so those members are not on the list. */
	String LAST_EVENT = """
			(select max(e.endDate) from Booking b join b.eventId e where b.userId = u
			and b.bookingStatus not in (com.shiel.campaignapi.entity.Booking$BookingStatus.CANCELLED, com.shiel.campaignapi.entity.Booking$BookingStatus.REJECTED)
			and (e.status is null or e.status <> com.shiel.campaignapi.entity.Event$EventStatus.CANCELLED))""";

	/** A contact from before the last event is out of date: the member came again after it. */
	String WHERE = """
			 where (u.status is null or u.status <> com.shiel.campaignapi.entity.User$UserStatus.DEACTIVATED)
			and (lower(u.fullName) like :search escape '!' or u.phone like :search escape '!')
			and\s""" + LAST_EVENT + """
			 < :before
			and (exists (select f from FollowUp f where f.userId = u.userId and f.status in :statuses and f.updatedAt >\s""" + LAST_EVENT + """
			)
			or (:notContacted = true and not exists (select f from FollowUp f where f.userId = u.userId and f.updatedAt >\s""" + LAST_EVENT + """
			)))""";

	/**
	 * Members whose last event ended before a date, the most recent first. notContacted adds those without an
	 * up-to-date contact.
	 */
	@Query(value = "select u from User u" + WHERE + " order by " + LAST_EVENT + " desc, u.userId", countQuery = "select count(u) from User u" + WHERE)
	Page<User> findMissing(@Param("before") Date before, @Param("search") String search,
			@Param("statuses") Collection<FollowUp.Status> statuses,
			@Param("notContacted") boolean notContacted, Pageable pageable);
}
