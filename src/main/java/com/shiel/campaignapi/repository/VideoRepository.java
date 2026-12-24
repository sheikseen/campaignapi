package com.shiel.campaignapi.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.shiel.campaignapi.entity.Video;

public interface VideoRepository extends JpaRepository<Video, Long>, JpaSpecificationExecutor<Video> {

	/** Also finds deleted videos. */
	Optional<Video> findByYoutubeId(String youtubeId);

	/** Also finds deleted videos. */
	List<Video> findByYoutubeIdIn(Collection<String> youtubeIds);

	@Modifying
	@Query("update Video v set v.playlistId = null where v.playlistId = :playlistId")
	void clearPlaylist(Long playlistId);
}
