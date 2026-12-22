package com.shiel.campaignapi.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Keeps uploaded images in a folder on this server. WebConfig serves them under /images.
 * shortcut: replaced images stay on disk, because a duplicated event shares its image; clean up when space runs low.
 */
@Service
public class ImageService {
	private final Path folder;
	private final String publicUrl;

	/** PUBLIC_URL is the server root without /api. Without it, links use the address the upload was sent to. */
	public ImageService(@Value("${UPLOAD_DIR:uploads}") String folder, @Value("${PUBLIC_URL:}") String publicUrl) {
		this.folder = Path.of(folder);
		this.publicUrl = publicUrl;
	}

	/** Returns the full link, which is what the mobile app needs in the image fields. */
	public String save(MultipartFile file) throws IOException {
		byte[] content = file.getBytes();
		String extension = extensionOf(content);
		if (extension == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a JPG, PNG or WebP image.");
		}
		String name = UUID.randomUUID() + extension;
		Files.createDirectories(folder);
		Files.write(folder.resolve(name), content);

		ServletUriComponentsBuilder here = ServletUriComponentsBuilder.fromCurrentContextPath();
		String root = publicUrl.isBlank() ? here.toUriString()
				: publicUrl.replaceAll("/+$", "") + here.build().getPath();
		return root + "/images/" + name;
	}

	/** Decided by the content, because the sender chooses the file name and type. Null when it is not an image we accept. */
	static String extensionOf(byte[] content) {
		String start = new String(content, 0, Math.min(content.length, 12), StandardCharsets.ISO_8859_1);
		if (start.startsWith("\u00FF\u00D8\u00FF")) {
			return ".jpg";
		}
		if (start.startsWith("\u0089PNG\r\n")) {
			return ".png";
		}
		return start.startsWith("RIFF") && start.endsWith("WEBP") ? ".webp" : null;
	}
}
