package com.shiel.campaignapi.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.shiel.campaignapi.entity.Meeting;

import jakarta.persistence.LockModeType;

public interface MeetingRepository  extends JpaRepository<Meeting, String>{
boolean existsByTitle(String title);

	/** Two people mark attendance at the same door, and the totals must count both. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Meeting m where m.meetingId = :meetingId")
	Optional<Meeting> findLocked(Long meetingId);

}
