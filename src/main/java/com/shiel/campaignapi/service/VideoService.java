package com.shiel.campaignapi.service;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.VideoPlaylistRequest;
import com.shiel.campaignapi.dto.VideoUpdateRequest;
import com.shiel.campaignapi.entity.Video;
import com.shiel.campaignapi.entity.VideoPlaylist;
import com.shiel.campaignapi.entity.YoutubeChannel;
import com.shiel.campaignapi.repository.VideoPlaylistRepository;
import com.shiel.campaignapi.repository.VideoRepository;
import com.shiel.campaignapi.repository.YoutubeChannelRepository;
import com.shiel.campaignapi.service.YoutubeClient.ChannelInfo;
import com.shiel.campaignapi.service.YoutubeClient.VideoInfo;

import jakarta.persistence.criteria.Predicate;

/** Videos for the mobile app. New ones come from the channels by themselves; the admin decides what is shown. */
@Service
public class VideoService {
	private static final Logger logger = LoggerFactory.getLogger(VideoService.class);
	private static final int MAX_TEXT = 255;
	private static final int MAX_ORDER = 999;
	private static final int MAX_PAGE = 50;
	private static final Sort FEATURED_THEN_NEWEST = Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("publishedAt"),
			Sort.Order.desc("videoId"));
	private static final Pattern CHANNEL_ID = Pattern.compile("(?:^|/channel/)(UC[\\w-]{22})(?![\\w-])");
	private static final Pattern HANDLE = Pattern.compile("(?:^|youtube\\.com/)@([^/?#\\s]+)");
	private static final Pattern VIDEO_ID = Pattern
			.compile("(?:^|[?&]v=|youtu\\.be/|/shorts/|/live/|/embed/)([\\w-]{11})(?![\\w-])");

	private final VideoRepository videos;
	private final VideoPlaylistRepository playlists;
	private final YoutubeChannelRepository channels;
	private final YoutubeClient youtube;

	public VideoService(VideoRepository videos, VideoPlaylistRepository playlists, YoutubeChannelRepository channels,
			YoutubeClient youtube) {
		this.videos = videos;
		this.playlists = playlists;
		this.channels = channels;
		this.youtube = youtube;
	}

	// Videos

	/** What the mobile app shows. */
	public PageResponse<Video> findVisible(Long playlistId, int page, int size) {
		return find(null, null, playlistId, true, PageRequest.of(Math.max(page, 0),
				Math.min(Math.max(size, 1), MAX_PAGE), FEATURED_THEN_NEWEST));
	}

	/** channel is YouTube's ID. */
	public PageResponse<Video> find(String q, String channel, Long playlistId, Boolean visible, Pageable pageable) {
		Specification<Video> filter = (root, query, cb) -> {
			List<Predicate> all = new ArrayList<>();
			all.add(cb.isFalse(root.get("deleted")));
			if (q != null && !q.isBlank()) {
				all.add(AdminService.contains(cb, q, root.get("title"), root.get("channelTitle")));
			}
			if (channel != null && !channel.isBlank()) {
				all.add(cb.equal(root.get("channelYoutubeId"), channel));
			}
			if (playlistId != null) {
				all.add(cb.equal(root.get("playlistId"), playlistId));
			}
			if (visible != null) {
				all.add(cb.equal(root.get("visible"), visible));
			}
			return cb.and(all.toArray(Predicate[]::new));
		};
		return PageResponse.of(videos.findAll(filter, pageable));
	}

	/** Also for videos that are older than the channel, or from another channel. */
	public Video addVideo(String link) {
		Matcher matcher = VIDEO_ID.matcher(link == null ? "" : link.trim());
		if (!matcher.find()) {
			throw new IllegalArgumentException("This is not a link to a YouTube video");
		}
		String youtubeId = matcher.group(1);
		Video saved = videos.findByYoutubeId(youtubeId).orElse(null);
		if (saved != null && !saved.isDeleted()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This video is already in the list.");
		}
		VideoInfo info = youtube.findVideos(List.of(youtubeId)).stream().findFirst().orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "YouTube has no public video with this link."));
		if (info.upcoming()) {
			throw new IllegalArgumentException("This stream or premiere has not started yet");
		}
		if (!info.playable()) {
			throw new IllegalArgumentException("This video cannot be played outside YouTube");
		}
		if (saved == null) {
			return videos.save(toVideo(info));
		}
		saved.restore();
		return videos.save(saved);
	}

	public Video updateVideo(Long videoId, VideoUpdateRequest request) {
		Video video = findVideo(videoId);
		if (request.visible() != null) {
			video.setVisible(request.visible());
		}
		if (request.featured() != null) {
			video.setFeatured(request.featured());
		}
		if (request.playlistId() != null) {
			video.setPlaylistId(request.playlistId() == 0 ? null : findPlaylist(request.playlistId()).getPlaylistId());
		}
		return videos.save(video);
	}

	public Video deleteVideo(Long videoId) {
		Video video = findVideo(videoId);
		video.delete();
		return videos.save(video);
	}

	private Video findVideo(Long videoId) {
		return videos.findById(videoId).filter(video -> !video.isDeleted())
				.orElseThrow(() -> gone("This video is not in the list any more."));
	}

	// Playlists

	public List<VideoPlaylist> findPlaylists() {
		return playlists.findAllByOrderBySortOrderAscPlaylistIdAsc();
	}

	public List<VideoPlaylist> findActivePlaylists() {
		return playlists.findByActiveTrueOrderBySortOrderAscPlaylistIdAsc();
	}

	public VideoPlaylist addPlaylist(VideoPlaylistRequest request) {
		return save(new VideoPlaylist(), request);
	}

	public VideoPlaylist updatePlaylist(Long playlistId, VideoPlaylistRequest request) {
		return save(findPlaylist(playlistId), request);
	}

	/** The videos stay, in no playlist. */
	@Transactional
	public VideoPlaylist deletePlaylist(Long playlistId) {
		VideoPlaylist playlist = findPlaylist(playlistId);
		videos.clearPlaylist(playlistId);
		playlists.delete(playlist);
		return playlist;
	}

	private VideoPlaylist findPlaylist(Long playlistId) {
		return playlists.findById(playlistId).orElseThrow(() -> gone("This playlist does not exist any more."));
	}

	private VideoPlaylist save(VideoPlaylist playlist, VideoPlaylistRequest request) {
		if (request.title() == null || request.title().isBlank() || request.title().length() > MAX_TEXT) {
			throw new IllegalArgumentException("Enter a title with " + MAX_TEXT + " characters at most");
		}
		if (request.sortOrder() < 0 || request.sortOrder() > MAX_ORDER) {
			throw new IllegalArgumentException("The order must be from 0 to " + MAX_ORDER);
		}
		playlist.set(request.title(), request.sortOrder(), request.active());
		return playlists.save(playlist);
	}

	// Channels

	public List<YoutubeChannel> findChannels() {
		return channels.findAllByOrderByTitle();
	}

	/** Takes a link with the name or the ID of a channel, or one of them alone. */
	public YoutubeChannel addChannel(String link) {
		String text = link == null ? "" : link.trim();
		Matcher id = CHANNEL_ID.matcher(text);
		Matcher handle = HANDLE.matcher(text);
		ChannelInfo info;
		if (id.find()) {
			info = youtube.findChannelById(id.group(1)).orElse(null);
		} else if (handle.find()) {
			// The address bar encodes names that are not in Latin letters.
			info = youtube.findChannelByHandle(URLDecoder.decode(handle.group(1), StandardCharsets.UTF_8)).orElse(null);
		} else {
			throw new IllegalArgumentException("Enter a channel link such as https://www.youtube.com/@name");
		}
		if (info == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "YouTube has no channel with this link.");
		}
		if (channels.existsByYoutubeId(info.youtubeId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, info.title() + " is already in the list.");
		}
		return channels.save(
				new YoutubeChannel(info.youtubeId(), info.title(), info.image(), info.uploadsId(), new Date()));
	}

	public YoutubeChannel setChannelActive(Long channelId, boolean active) {
		YoutubeChannel channel = findChannel(channelId);
		channel.setActive(active);
		return channels.save(channel);
	}

	/** The videos stay. */
	public YoutubeChannel deleteChannel(Long channelId) {
		YoutubeChannel channel = findChannel(channelId);
		channels.delete(channel);
		return channel;
	}

	private YoutubeChannel findChannel(Long channelId) {
		return channels.findById(channelId).orElseThrow(() -> gone("This channel is not in the list any more."));
	}

	// The check

	/** Not on the hour, when the reminders go out on the same thread. */
	@Scheduled(cron = "0 5/30 * * * *")
	public void checkOnSchedule() {
		if (youtube.hasKey()) {
			checkChannels();
		}
	}

	/** Adds new videos and never changes saved ones. Returns how many were added. */
	public synchronized int checkChannels() {
		int added = 0;
		for (YoutubeChannel channel : channels.findByActiveTrue()) {
			String error = null;
			try {
				added += addNewVideos(channel);
			} catch (ResponseStatusException e) {
				error = e.getReason();
			} catch (RuntimeException e) {
				logger.error("Channel {} could not be checked", channel.getTitle(), e);
				error = "The new videos could not be saved.";
			}
			channels.saveResult(channel.getChannelId(), new Date(),
					error != null && error.length() > MAX_TEXT ? error.substring(0, MAX_TEXT) : error);
		}
		return added;
	}

	private int addNewVideos(YoutubeChannel channel) {
		List<String> newest = youtube.findNewestVideoIds(channel.getUploadsId());
		Set<String> known = videos.findByYoutubeIdIn(newest).stream().map(Video::getYoutubeId)
				.collect(Collectors.toSet());
		List<Video> found = youtube.findVideos(newest.stream().filter(id -> !known.contains(id)).toList()).stream()
				.filter(info -> info.playable() && !info.upcoming() && info.publishedAt().after(channel.getAddedAt()))
				.map(VideoService::toVideo).toList();
		videos.saveAll(found);
		return found.size();
	}

	private static Video toVideo(VideoInfo info) {
		return new Video(info.youtubeId(), info.title(), info.thumbnail(), info.channelYoutubeId(),
				info.channelTitle(), info.publishedAt());
	}

	private static ResponseStatusException gone(String message) {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
	}
}
