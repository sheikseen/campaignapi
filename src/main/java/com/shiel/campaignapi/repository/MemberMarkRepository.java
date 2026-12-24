package com.shiel.campaignapi.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import com.shiel.campaignapi.entity.MemberMark;
import com.shiel.campaignapi.entity.MemberMark.Kind;

public interface MemberMarkRepository extends JpaRepository<MemberMark, Long> {

	interface Total {
		Long getRecordId();

		Long getTotal();
	}

	/** Returns 0 when the member did this before, also when two taps arrive at the same moment. */
	@Transactional
	@Modifying
	@Query(value = "insert ignore into member_mark (kind, recordid, userid, createdat) values (:kind, :recordId, :userId, now())", nativeQuery = true)
	int add(String kind, Long recordId, Integer userId);

	@Transactional
	@Modifying
	@Query("delete from MemberMark m where m.kind = :kind and m.recordId = :recordId and m.userId = :userId")
	void remove(Kind kind, Long recordId, Integer userId);

	@Transactional
	@Modifying
	@Query("delete from MemberMark m where m.kind in :kinds and m.recordId = :recordId")
	void removeAll(Collection<Kind> kinds, Long recordId);

	long countByKindAndRecordId(Kind kind, Long recordId);

	@Query("select m.recordId as recordId, count(m) as total from MemberMark m where m.kind = :kind and m.recordId in :recordIds group by m.recordId")
	List<Total> findTotals(Kind kind, Collection<Long> recordIds);

	default Map<Long, Long> totals(Kind kind, Collection<Long> recordIds) {
		return findTotals(kind, recordIds).stream().collect(Collectors.toMap(Total::getRecordId, Total::getTotal));
	}

	/** Which of the records this member marked. */
	@Query("select m.recordId from MemberMark m where m.kind = :kind and m.userId = :userId and m.recordId in :recordIds")
	Set<Long> findMarked(Kind kind, Integer userId, Collection<Long> recordIds);
}
