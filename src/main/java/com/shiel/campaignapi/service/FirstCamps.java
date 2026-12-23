package com.shiel.campaignapi.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Booking.BookingStatus;
import com.shiel.campaignapi.entity.Event.EventStatus;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/** Finds the bookings of new members: the first camp the person who booked comes to. */
@Component
public class FirstCamps {
	private final EntityManager entityManager;

	public FirstCamps(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	/** The IDs of the bookings that are a first camp. */
	public Set<Long> among(Collection<Booking> bookings) {
		if (bookings.isEmpty()) {
			return Set.of();
		}
		CriteriaBuilder cb = entityManager.getCriteriaBuilder();
		CriteriaQuery<Long> query = cb.createQuery(Long.class);
		Root<Booking> booking = query.from(Booking.class);
		query.select(booking.get("bookingId")).where(
				booking.get("bookingId").in(bookings.stream().map(Booking::getBookingId).toList()),
				isFirst(booking, query, cb));
		return new HashSet<>(entityManager.createQuery(query).getResultList());
	}

	/** No camp with an earlier start, and no word from staff that the member came before. */
	static Predicate isFirst(Root<Booking> booking, AbstractQuery<?> query, CriteriaBuilder cb) {
		Subquery<Long> earlier = query.subquery(Long.class);
		Root<Booking> other = earlier.from(Booking.class);
		earlier.select(other.get("bookingId")).where(cb.equal(other.get("userId"), booking.get("userId")),
				comes(other, cb),
				cb.or(cb.isNull(other.get("eventId").get("status")),
						cb.notEqual(other.get("eventId").get("status"), EventStatus.CANCELLED)),
				cb.lessThan(other.get("eventId").<java.util.Date>get("startDate"),
						booking.get("eventId").<java.util.Date>get("startDate")));
		return cb.and(comes(booking, cb), cb.or(cb.isNull(booking.get("userId").get("cameBefore")),
				cb.isFalse(booking.get("userId").get("cameBefore"))), cb.not(cb.exists(earlier)));
	}

	/** The same rule as Booking.isBookerAttending: only their family comes, or nobody, does not count. */
	private static Predicate comes(Root<Booking> booking, CriteriaBuilder cb) {
		return cb.and(
				cb.or(cb.isNull(booking.get("bookingStatus")),
						booking.get("bookingStatus").in(BookingStatus.PENDING, BookingStatus.CONFIRMED,
								BookingStatus.COMPLETED)),
				cb.or(cb.isNull(booking.get("selfAttending")), cb.isTrue(booking.get("selfAttending"))));
	}
}
