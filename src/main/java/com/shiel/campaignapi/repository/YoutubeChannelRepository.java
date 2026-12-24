package com.shiel.campaignapi.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import com.shiel.campaignapi.entity.YoutubeChannel;

public interface YoutubeChannelRepository extends JpaRepository<YoutubeChannel, Long> {

	List<YoutubeChannel> findAllByOrderByTitle();

	List<YoutubeChannel> findByActiveTrue();

	boolean existsByYoutubeId(String youtubeId);

	/** Not a save: that would undo a change, or bring back a channel, from while the check was running. */
	@Transactional
	@Modifying
	@Query("update YoutubeChannel c set c.lastCheckedAt = :at, c.lastError = :error where c.channelId = :channelId")
	void saveResult(Long channelId, Date at, String error);
}
