package com.shiel.campaignapi.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shiel.campaignapi.entity.MeetingAttendance;

public interface MeetingAttendanceRepository extends JpaRepository<MeetingAttendance, Long> {

	List<MeetingAttendance> findAllByOrderByDate();

	Optional<MeetingAttendance> findByMeetingIdAndDate(Long meetingId, LocalDate date);

	void deleteByMeetingId(Long meetingId);
}
