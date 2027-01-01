package com.shiel.campaignapi.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shiel.campaignapi.entity.MeetingVisit;

public interface MeetingVisitRepository extends JpaRepository<MeetingVisit, Long> {

	List<MeetingVisit> findByMeetingIdOrderByDate(Long meetingId);

	List<MeetingVisit> findByVisitorId(Long visitorId);

	List<MeetingVisit> findByUserId(Integer userId);

	void deleteByMeetingIdAndDate(Long meetingId, LocalDate date);

	void deleteByMeetingId(Long meetingId);
}
