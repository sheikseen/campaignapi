package com.shiel.campaignapi.service;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.DependentDto;
import com.shiel.campaignapi.entity.Booking;
import com.shiel.campaignapi.entity.Dependent;
import com.shiel.campaignapi.repository.BookingRepository;
import com.shiel.campaignapi.repository.DependentRepository;
import com.shiel.campaignapi.repository.EventRepository;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;

@Service
public class DependentsService {
	private final DependentRepository dependentRepository;
	private final BookingRepository bookingRepository;
	
	@Autowired
	EventRepository eventRepository;
	public DependentsService(DependentRepository dependentRepository, BookingRepository bookingRepository) {
		this.dependentRepository = dependentRepository;
		this.bookingRepository = bookingRepository;
	}

	/** Returns null when there is no such dependent. A new age can change the fee, and then the booking total too. */
	@Transactional
	public Dependent updateDependent(DependentDto dependentDto) {
		requireAge(dependentDto);
		Booking booking = bookingRepository.findForUpdateByDependent(dependentDto.getDependentId()).orElse(null);
		Dependent dependent = dependentRepository.findById(dependentDto.getDependentId()).orElse(null);
		if (dependent == null) {
			return null;
		}
		CurrentUser.requireSelfOrManager(dependent.ownerId());

		if (booking != null && booking.getEventId() != null && booking.getTotalAmount() != null) {
			booking.setTotalAmount(booking.getTotalAmount()
					.subtract(booking.getEventId().feeForAge(dependent.getAge()))
					.add(booking.getEventId().feeForAge(dependentDto.getAge())));
			bookingRepository.save(booking);
		}
		dependent.setName(dependentDto.getName());
		dependent.setPhone(dependentDto.getPhone());
		dependent.setPlace(dependentDto.getPlace());
		dependent.setGender(dependentDto.getGender());
		dependent.setAge(dependentDto.getAge());
		dependent.setRelation(dependentDto.getRelation());
		return dependentRepository.save(dependent);
	}

	static void requireAge(DependentDto dependent) {
		if (dependent.getAge() == null || dependent.getAge() < 0 || dependent.getAge() > 120) {
			throw new IllegalArgumentException("Every participant needs an age from 0 to 120");
		}
	}

	@Transactional
	public DependentDto deleteDependentById(@Valid Long dependentId) {
		try {
			Dependent dependent = dependentRepository.findById(dependentId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
							"Dependent not found with ID: " + dependentId));
			CurrentUser.requireSelfOrAdmin(dependent.ownerId());

			Booking booking = dependent.getBookingId();

			if (booking != null) {
				booking.getEventId().requireNotOver();

				booking.getDependents().remove(dependent);
				booking.setDependentCount(booking.getDependents().size());
				
				BigDecimal amountToSubtract = booking.getEventId().feeForAge(dependent.getAge());

				booking.setTotalAmount(booking.getTotalAmount().subtract(amountToSubtract));

				if (booking.getBookingStatus() == Booking.BookingStatus.DEPENDENT
						&& booking.getDependents().isEmpty()) {
					booking.setBookingStatus(Booking.BookingStatus.CANCELLED);
				}
				eventRepository.releaseSeat(booking.getEventId().getEventId());
				bookingRepository.save(booking);
			}
			
			return mapToDependentDto(dependent);
		} catch (Exception e) {
			throw new RuntimeException("Error deleting dependent with ID: " + dependentId, e);
		}

	}

	private DependentDto mapToDependentDto(Dependent dependent) {
		DependentDto dependentDto = new DependentDto();
		dependentDto.setDependentId(dependent.getDependentId());
		dependentDto.setName(dependent.getName());
		dependentDto.setPhone(dependent.getPhone());
		dependentDto.setPlace(dependent.getPlace());
		dependentDto.setGender(dependent.getGender());
		dependentDto.setAge(dependent.getAge());
		dependentDto.setRelation(dependent.getRelation());

		return dependentDto;
	}

}
