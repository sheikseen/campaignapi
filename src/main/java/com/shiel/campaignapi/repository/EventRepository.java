package com.shiel.campaignapi.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shiel.campaignapi.entity.Event;
import com.shiel.campaignapi.entity.Event.EventStatus;

public interface EventRepository extends JpaRepository<Event, String> {

	boolean existsByTitle(String title);

	boolean existsById(String id);
	 List<Event> findByEndDateBeforeAndStatusNot(Date now, EventStatus status);
}
