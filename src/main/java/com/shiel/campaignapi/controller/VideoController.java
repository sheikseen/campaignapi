package com.shiel.campaignapi.controller;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.VideoPlaylistRequest;
import com.shiel.campaignapi.dto.VideoUpdateRequest;
import com.shiel.campaignapi.dto.YoutubeLinkRequest;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.entity.Video;
import com.shiel.campaignapi.entity.VideoPlaylist;
import com.shiel.campaignapi.entity.YoutubeChannel;
import com.shiel.campaignapi.service.ActivityLogService;
import com.shiel.campaignapi.service.VideoService;

/** /videos is public, for the mobile app. An empty list is answered with [] and not with 404. */
@RestController
public class VideoController {
	private final VideoService videoService;
	private final ActivityLogService activityLog;

	public VideoController(VideoService videoService, ActivityLogService activityLog) {
		this.videoService = videoService;
		this.activityLog = activityLog;
	}

	/** Featured videos first, then the newest. At most 50 a page. */
	@GetMapping("/videos")
	public PageResponse<Video> getVisibleVideos(@RequestParam(required = false) Long playlistId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return videoService.findVisible(playlistId, page, size);
	}

	@GetMapping("/videos/playlists")
	public List<VideoPlaylist> getActivePlaylists() {
		return videoService.findActivePlaylists();
	}

	@GetMapping("/admin/videos")
	public PageResponse<Video> getVideos(@RequestParam(required = false) String q,
			@RequestParam(required = false) String channel, @RequestParam(required = false) Long playlistId,
			@RequestParam(required = false) Boolean visible,
			@PageableDefault(size = 20, sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return videoService.find(q, channel, playlistId, visible, pageable);
	}

	@PostMapping("/admin/videos")
	public Video addVideo(@RequestBody YoutubeLinkRequest request) {
		return logged(Action.VIDEO_ADDED, videoService.addVideo(request.link()));
	}

	@PostMapping("/admin/videos/{videoId}")
	public Video updateVideo(@PathVariable Long videoId, @RequestBody VideoUpdateRequest request) {
		return logged(Action.VIDEO_UPDATED, videoService.updateVideo(videoId, request));
	}

	@DeleteMapping("/admin/videos/{videoId}")
	public Video deleteVideo(@PathVariable Long videoId) {
		return logged(Action.VIDEO_DELETED, videoService.deleteVideo(videoId));
	}

	@GetMapping("/admin/video-playlists")
	public List<VideoPlaylist> getPlaylists() {
		return videoService.findPlaylists();
	}

	@PostMapping("/admin/video-playlists")
	public VideoPlaylist addPlaylist(@RequestBody VideoPlaylistRequest request) {
		return logged(Action.VIDEO_PLAYLIST_ADDED, videoService.addPlaylist(request));
	}

	@PostMapping("/admin/video-playlists/{playlistId}")
	public VideoPlaylist updatePlaylist(@PathVariable Long playlistId, @RequestBody VideoPlaylistRequest request) {
		return logged(Action.VIDEO_PLAYLIST_UPDATED, videoService.updatePlaylist(playlistId, request));
	}

	@DeleteMapping("/admin/video-playlists/{playlistId}")
	public VideoPlaylist deletePlaylist(@PathVariable Long playlistId) {
		return logged(Action.VIDEO_PLAYLIST_DELETED, videoService.deletePlaylist(playlistId));
	}

	@GetMapping("/admin/youtube-channels")
	public List<YoutubeChannel> getChannels() {
		return videoService.findChannels();
	}

	@PostMapping("/admin/youtube-channels")
	public YoutubeChannel addChannel(@RequestBody YoutubeLinkRequest request) {
		return logged(Action.VIDEO_CHANNEL_ADDED, videoService.addChannel(request.link()));
	}

	/** Does now what the server does every 30 minutes. */
	@PostMapping("/admin/youtube-channels/check")
	public Map<String, Integer> checkChannels() {
		return Map.of("added", videoService.checkChannels());
	}

	@PostMapping("/admin/youtube-channels/{channelId}/active")
	public YoutubeChannel setChannelActive(@PathVariable Long channelId, @RequestParam boolean active) {
		return logged(Action.VIDEO_CHANNEL_UPDATED, videoService.setChannelActive(channelId, active));
	}

	@DeleteMapping("/admin/youtube-channels/{channelId}")
	public YoutubeChannel deleteChannel(@PathVariable Long channelId) {
		return logged(Action.VIDEO_CHANNEL_DELETED, videoService.deleteChannel(channelId));
	}

	private Video logged(Action action, Video video) {
		activityLog.record(action, video.getVideoId(), video.getTitle());
		return video;
	}

	private VideoPlaylist logged(Action action, VideoPlaylist playlist) {
		activityLog.record(action, playlist.getPlaylistId(), playlist.getTitle());
		return playlist;
	}

	private YoutubeChannel logged(Action action, YoutubeChannel channel) {
		activityLog.record(action, channel.getChannelId(), channel.getTitle());
		return channel;
	}
}
