package com.shiel.campaignapi.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.MediaDto;
import com.shiel.campaignapi.entity.Media;
import com.shiel.campaignapi.service.MediaService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/medias")
public class MediaController {

	@Autowired
	MediaService mediaService;


	@PostMapping("/add")
	public ResponseEntity<?> addMedia(@RequestBody MediaDto mediaDto) {
		
		Media mediaid = mediaService.saveMedia(mediaDto);
		String message = String.format("Media registered successfully!", mediaid);
		return ResponseEntity.ok(message);

	}

	
	@GetMapping("/all")
	public ResponseEntity<?> getAllMedia() {
		List<Media> medias = mediaService.findAllMedias();
		if (medias.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Medias Found");
		} else {
			return ResponseEntity.ok().body(medias);
		}
	}


	@PostMapping("/update/{mediaId}")
	public ResponseEntity<?> updateMedia(@PathVariable("mediaId") Long mediaId,
			@Valid @RequestBody MediaDto mediaDto) {

		if (mediaId == null || mediaDto == null) {
			return ResponseEntity.badRequest().body("Media Id cannot be null");
		}
		if (!mediaId.equals(mediaDto.getMediaId())) {
			return ResponseEntity.badRequest().body("Invalid Media ID in the request");

		}

		Media updatedMedia = mediaService.updateMedia(mediaDto);
		if (updatedMedia == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Media Not found");
		} else {
			return ResponseEntity.ok().body(updatedMedia);
		}

	}

	@DeleteMapping("/delete/{mediaId}")
	public ResponseEntity<?> deleteMediaById(@PathVariable("mediaId") @Valid Long mediaId) {

		if (mediaId == null) {
			return ResponseEntity.badRequest().body("Media Id cannot be Null");
		}
		MediaDto media = mediaService.deleteMediaById(mediaId);
		if (media == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Media not found with ID: " + mediaId);
		}
		return ResponseEntity.ok().body("Media deleted successfully");

	}
	
	@GetMapping("{mediaId}")
	public ResponseEntity<?> getMediaById(@PathVariable("mediaId") @Valid String mediaId) {
		if (mediaId.isBlank()) {
			return ResponseEntity.badRequest().body("Media Id cannot be null");
		}
		MediaDto mediaDto = mediaService.findMediaById(mediaId);
		if (mediaDto == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No Media found");
		} else {
			return ResponseEntity.ok().body(mediaDto);
		}
	}


}
