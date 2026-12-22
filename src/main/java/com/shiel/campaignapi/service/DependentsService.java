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

	public Dependent updateDependent(DependentDto dependentDto) {
		try {
			Optional<Dependent> dependentOptional = dependentRepository.findById(dependentDto.getDependentId());
			if (dependentOptional.isPresent()) {
				Dependent dependent = dependentOptional.get();
				CurrentUser.requireSelfOrAdmin(dependent.getUserId().getUserId());

				dependent.setName(dependentDto.getName());
				dependent.setPhone(dependentDto.getPhone());
				dependent.setPlace(dependentDto.getPlace());
				dependent.setGender(dependentDto.getGender());
				dependent.setAge(dependentDto.getAge());
				dependent.setRelation(dependentDto.getRelation());

				return dependentRepository.save(dependent);
			} else {
				return null;
			}
		} catch (Exception e) {
			throw new RuntimeException("Error updating dependent", e);
		}
	}

	@Transactional
	public DependentDto deleteDependentById(@Valid Long dependentId) {
		try {
			Dependent dependent = dependentRepository.findById(dependentId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
							"Dependent not found with ID: " + dependentId));
			CurrentUser.requireSelfOrAdmin(dependent.getUserId().getUserId());

			Booking booking = dependent.getBookingId();

			if (booking != null) {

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
