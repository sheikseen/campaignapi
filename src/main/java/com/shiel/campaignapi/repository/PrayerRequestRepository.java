package com.shiel.campaignapi.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.shiel.campaignapi.entity.PrayerRequest;

public interface PrayerRequestRepository
		extends JpaRepository<PrayerRequest, Long>, JpaSpecificationExecutor<PrayerRequest> {

	/** What the app shows, emergencies first, then the last approved or renewed. Members who closed their account are left out. */
	@Query("""
			select p from PrayerRequest p where p.teamOnly = false and p.expiresAt > :now
			and p.status in (com.shiel.campaignapi.entity.PrayerRequest$Status.APPROVED, com.shiel.campaignapi.entity.PrayerRequest$Status.ANSWERED)
			and exists (select u from User u where u.userId = p.userId
			and (u.status is null or u.status <> com.shiel.campaignapi.entity.User$UserStatus.DEACTIVATED))
			order by p.emergency desc, p.expiresAt desc, p.prayerId desc""")
	Page<PrayerRequest> findShown(Date now, Pageable pageable);

	List<PrayerRequest> findByUserIdOrderByCreatedAtDesc(Integer userId);

	/** Waiting, or approved and not too old. */
	@Query("""
			select count(p) from PrayerRequest p where p.userId = :userId
			and (p.status = com.shiel.campaignapi.entity.PrayerRequest$Status.WAITING
			or (p.status = com.shiel.campaignapi.entity.PrayerRequest$Status.APPROVED and p.expiresAt > :now))""")
	long countOpen(Integer userId, Date now);
}
