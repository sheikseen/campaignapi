package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.VideoUpdateRequest;
import com.shiel.campaignapi.entity.Video;
import com.shiel.campaignapi.entity.YoutubeChannel;
import com.shiel.campaignapi.repository.VideoPlaylistRepository;
import com.shiel.campaignapi.repository.VideoRepository;
import com.shiel.campaignapi.repository.YoutubeChannelRepository;
import com.shiel.campaignapi.service.YoutubeClient.ChannelInfo;
import com.shiel.campaignapi.service.YoutubeClient.VideoInfo;

class VideoServiceTest {
	private static final Date ADDED = new Date(1_000_000);
	private static final Date BEFORE = new Date(999_999);
	private static final Date AFTER = new Date(1_000_001);

	private final VideoRepository videos = mock(VideoRepository.class);
	private final YoutubeChannelRepository channels = mock(YoutubeChannelRepository.class);
	private final YoutubeClient youtube = mock(YoutubeClient.class);
	private final VideoService service = new VideoService(videos, mock(VideoPlaylistRepository.class), channels, youtube);
	private final List<Video> saved = new ArrayList<>();

	@BeforeEach
	void keepVideosInMemory() {
		when(videos.findByYoutubeIdIn(any())).thenAnswer(call -> saved.stream()
				.filter(video -> call.<Collection<String>>getArgument(0).contains(video.getYoutubeId())).toList());
		when(videos.findByYoutubeId(any())).thenAnswer(call -> saved.stream()
				.filter(video -> video.getYoutubeId().equals(call.getArgument(0))).findFirst());
		when(videos.saveAll(any())).thenAnswer(call -> {
			saved.addAll(call.getArgument(0));
			return call.getArgument(0);
		});
		when(videos.save(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void addsOnlyNewPlayableVideosAndEachOnce() {
		channelWith(info("new", AFTER, true, false), info("old", BEFORE, true, false),
				info("blocked", AFTER, false, false), info("planned", AFTER, true, true));

		assertEquals(1, service.checkChannels());
		assertEquals(0, service.checkChannels());
		assertEquals(List.of("new"), saved.stream().map(Video::getYoutubeId).toList());
		verify(channels, times(2)).saveResult(any(), any(), isNull());
	}

	@Test
	void aCheckKeepsWhatTheAdminChanged() {
		channelWith(info("hidden", AFTER, true, false), info("removed", AFTER, true, false));
		service.checkChannels();
		when(videos.findById(1L)).thenReturn(Optional.of(saved.get(0)));
		when(videos.findById(2L)).thenReturn(Optional.of(saved.get(1)));
		service.updateVideo(1L, new VideoUpdateRequest(false, null, null));
		service.deleteVideo(2L);

		assertEquals(0, service.checkChannels());
		assertEquals(2, saved.size());
		assertFalse(saved.get(0).isVisible());
		assertTrue(saved.get(1).isDeleted());
		assertThrows(ResponseStatusException.class, () -> service.deleteVideo(2L));
	}

	@Test
	void oneFailingChannelDoesNotStopTheOthers() {
		YoutubeChannel broken = new YoutubeChannel("UC1", "Broken", null, "UU1", ADDED);
		YoutubeChannel working = new YoutubeChannel("UC2", "Working", null, "UU2", ADDED);
		when(channels.findByActiveTrue()).thenReturn(List.of(broken, working));
		when(youtube.findNewestVideoIds("UU1"))
				.thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "YouTube could not be reached."));
		when(youtube.findNewestVideoIds("UU2")).thenReturn(List.of("new"));
		when(youtube.findVideos(List.of("new"))).thenReturn(List.of(info("new", AFTER, true, false)));

		assertEquals(1, service.checkChannels());
		verify(channels).saveResult(any(), any(), eq("YouTube could not be reached."));
		verify(channels).saveResult(any(), any(), isNull());
		verify(channels, never()).save(any());
	}

	@Test
	void readsEveryKindOfVideoLink() {
		VideoInfo info = info("lBi2JhjzOz0", BEFORE, true, false);
		when(youtube.findVideos(List.of("lBi2JhjzOz0"))).thenReturn(List.of(info));
		for (String link : List.of("https://www.youtube.com/watch?v=lBi2JhjzOz0", "https://youtu.be/lBi2JhjzOz0?si=abc",
				"https://m.youtube.com/watch?app=desktop&v=lBi2JhjzOz0&t=5s", "https://youtube.com/shorts/lBi2JhjzOz0",
				"https://www.youtube.com/live/lBi2JhjzOz0?feature=share", " lBi2JhjzOz0 ")) {
			assertEquals("lBi2JhjzOz0", service.addVideo(link).getYoutubeId(), link);
		}
		for (String wrong : List.of("", "https://www.youtube.com/@name", "https://youtu.be/short",
				"https://youtu.be/lBi2JhjzOz0toolong")) {
			assertThrows(IllegalArgumentException.class, () -> service.addVideo(wrong), wrong);
		}
	}

	@Test
	void addingADeletedVideoByLinkBringsItBack() {
		channelWith(info("lBi2JhjzOz0", AFTER, true, false));
		service.checkChannels();
		assertThrows(ResponseStatusException.class, () -> service.addVideo("https://youtu.be/lBi2JhjzOz0"));

		saved.get(0).setVisible(false);
		saved.get(0).delete();
		assertSame(saved.get(0), service.addVideo("https://youtu.be/lBi2JhjzOz0"));
		assertFalse(saved.get(0).isDeleted());
		assertTrue(saved.get(0).isVisible());
	}

	@Test
	void readsChannelLinks() {
		ChannelInfo info = new ChannelInfo("UCs_R6NLNdZ0viPUcxZQOdpA", "Jesus Vision", null, "UU1");
		when(youtube.findChannelByHandle("JesusVisionDM")).thenReturn(Optional.of(info));
		when(youtube.findChannelByHandle("\u0d05\u0d2e")).thenReturn(Optional.of(info));
		when(youtube.findChannelById("UCs_R6NLNdZ0viPUcxZQOdpA")).thenReturn(Optional.of(info));
		when(channels.save(any())).thenAnswer(call -> call.getArgument(0));
		for (String link : List.of("https://www.youtube.com/@JesusVisionDM/videos", "@JesusVisionDM",
				"https://www.youtube.com/@%E0%B4%85%E0%B4%AE",
				"https://www.youtube.com/channel/UCs_R6NLNdZ0viPUcxZQOdpA?sub=1", "UCs_R6NLNdZ0viPUcxZQOdpA")) {
			assertEquals("Jesus Vision", service.addChannel(link).getTitle(), link);
		}
		assertThrows(IllegalArgumentException.class, () -> service.addChannel("https://example.com/name"));
		when(channels.existsByYoutubeId("UCs_R6NLNdZ0viPUcxZQOdpA")).thenReturn(true);
		assertThrows(ResponseStatusException.class, () -> service.addChannel("@JesusVisionDM"));
	}

	private void channelWith(VideoInfo... infos) {
		when(channels.findByActiveTrue()).thenReturn(List.of(new YoutubeChannel("UC1", "Channel", null, "UU1", ADDED)));
		when(youtube.findNewestVideoIds("UU1")).thenReturn(List.of(infos).stream().map(VideoInfo::youtubeId).toList());
		when(youtube.findVideos(any())).thenAnswer(call -> List.of(infos).stream()
				.filter(info -> call.<Collection<String>>getArgument(0).contains(info.youtubeId())).toList());
	}

	private static VideoInfo info(String id, Date publishedAt, boolean playable, boolean upcoming) {
		return new VideoInfo(id, "Title", null, "UC1", "Channel", publishedAt, playable, upcoming);
	}
}
