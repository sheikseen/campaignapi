package com.shiel.campaignapi.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shiel.campaignapi.entity.SocialLink;

public interface SocialLinkRepository extends JpaRepository<SocialLink, Long> {

	List<SocialLink> findAllByOrderBySortOrderAscLinkIdAsc();

	List<SocialLink> findByActiveTrueOrderBySortOrderAscLinkIdAsc();
}
