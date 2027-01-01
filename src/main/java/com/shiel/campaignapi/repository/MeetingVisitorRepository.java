package com.shiel.campaignapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.shiel.campaignapi.entity.MeetingVisitor;

public interface MeetingVisitorRepository
		extends JpaRepository<MeetingVisitor, Long>, JpaSpecificationExecutor<MeetingVisitor> {
}
