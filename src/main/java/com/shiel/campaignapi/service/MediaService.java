package com.shiel.campaignapi.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.shiel.campaignapi.dto.MediaDto;
import com.shiel.campaignapi.entity.Media;
import com.shiel.campaignapi.repository.MediaRepository;

import jakarta.validation.Valid;

@Service
public class MediaService {

	private final MediaRepository mediaRepository;
	private static final Logger logger = LoggerFactory.getLogger(MediaService.class);

	public MediaService(MediaRepository mediaRepository) {
		this.mediaRepository = mediaRepository;
	}

	public Media saveMedia(MediaDto mediaDto) {
		logger.info("Save Media: {}", mediaDto);
		try {
			Media media = new Media();
			media.setTitle(mediaDto.getTitle());
			media.setImage(mediaDto.getImage());
			media.setVideo(mediaDto.getVideo());
			media.setUrl(mediaDto.getUrl());

			return mediaRepository.save(media);

		} catch (Exception e) {
			logger.error("Error saving media: {}", mediaDto, e);
			throw new RuntimeException("Error saving media", e);
		}
	}

	public List<Media> findAllMedias() {
		List<Media> medias = new ArrayList<>();
		mediaRepository.findAll().forEach(medias::add);
		return medias;
	}

	public Media updateMedia(MediaDto mediaDto) {
		logger.info("Updating media: {}", mediaDto);
		try {
			Optional<Media> optionalMedia = mediaRepository.findById(mediaDto.getMediaId().toString());
			if (optionalMedia.isPresent()) {
				Media media = optionalMedia.get();

				media.setTitle(mediaDto.getTitle());
				media.setImage(mediaDto.getImage());
				media.setVideo(mediaDto.getVideo());
				media.setUrl(mediaDto.getUrl());
				return mediaRepository.save(media);
			} else {
				logger.warn("Media not found with ID: {}", mediaDto.getMediaId());
				throw new RuntimeException("Media not found with id " + mediaDto.getMediaId());
			}

		} catch (Exception e) {
			logger.error("Error updating media: {}", mediaDto, e);
			throw new RuntimeException("Error updating media", e);
		}

	}

	public MediaDto findMediaById(@Valid String mediaId) {
		return mediaRepository.findById(mediaId).map(this::mapToMediatDto).orElse(null);

	}

	public MediaDto deleteMediaById(@Valid Long mediaId) {
		logger.info("Deleting media by ID: {}", mediaId);
		try {
			Optional<Media> optionalMedia = mediaRepository.findById(mediaId.toString());
			if (optionalMedia.isPresent()) {
				Media media = optionalMedia.get();
				mediaRepository.delete(media);

				return mapToMediatDto(media);
			} else {

				return null;
			}
		} catch (Exception e) {
			logger.error("Error deleting media by ID: {}", mediaId, e);
			throw new RuntimeException("Error deleting media", e);
		}
	}

	private MediaDto mapToMediatDto(Media media) {
		MediaDto mediaDto = new MediaDto();
		mediaDto.setTitle(media.getTitle());
		mediaDto.setImage(media.getImage());
		mediaDto.setVideo(media.getVideo());
		mediaDto.setUrl(media.getUrl());
		return mediaDto;

	}

}
