package com.shiel.campaignapi.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shiel.campaignapi.entity.VideoPlaylist;

public interface VideoPlaylistRepository extends JpaRepository<VideoPlaylist, Long> {

	List<VideoPlaylist> findAllByOrderBySortOrderAscPlaylistIdAsc();

	List<VideoPlaylist> findByActiveTrueOrderBySortOrderAscPlaylistIdAsc();
}
