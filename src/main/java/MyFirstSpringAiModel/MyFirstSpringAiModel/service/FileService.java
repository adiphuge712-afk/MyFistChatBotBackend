package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.UploadedFile;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.extract.TextExtractor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.UploadedFileRepository;

/** Stores uploads as extracted text so their content can be given to the model as context. */
@Service
public class FileService {

	static final long MAX_BYTES = 10L * 1024 * 1024;
	static final int MAX_STORED_CHARS = 200_000;
	static final int MAX_FILES_PER_USER = 100;

	private final UploadedFileRepository files;
	private final List<TextExtractor> extractors;
	private final Clock clock;

	public FileService(UploadedFileRepository files, List<TextExtractor> extractors, Clock clock) {
		this.files = files;
		this.extractors = extractors;
		this.clock = clock;
	}

	public UploadedFile store(AuthenticatedUser user, MultipartFile upload) {
		if (upload == null || upload.isEmpty()) {
			throw ApiException.badRequest("File is empty");
		}
		if (upload.getSize() > MAX_BYTES) {
			throw ApiException.badRequest("File is too large (max 10 MB)");
		}
		if (files.countByUserId(user.id()) >= MAX_FILES_PER_USER) {
			throw ApiException.badRequest("File limit reached (" + MAX_FILES_PER_USER + " files per account)");
		}
		String name = sanitizeName(upload.getOriginalFilename());
		String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
		TextExtractor extractor = extractors.stream().filter(e -> e.supports(extension)).findFirst()
				.orElseThrow(() -> ApiException.badRequest(
						"Unsupported file type. Upload a .pdf, .docx or text-based file such as .txt, .md, .csv or .json"));

		String content;
		try {
			content = extractor.extract(upload.getBytes());
		} catch (IllegalArgumentException e) {
			throw ApiException.badRequest(e.getMessage());
		} catch (IOException | RuntimeException e) {
			throw ApiException.badRequest("Could not read the uploaded file");
		}
		content = content.replace("\0", "").strip();
		if (content.isEmpty()) {
			throw ApiException.badRequest("No readable text found in the file");
		}
		if (content.length() > MAX_STORED_CHARS) {
			content = content.substring(0, MAX_STORED_CHARS);
		}
		return files.save(new UploadedFile(user.id(), name, content, clock.instant()));
	}

	public UploadedFile find(AuthenticatedUser user, Long id) {
		return files.findByIdAndUserId(id, user.id()).orElseThrow(() -> ApiException.notFound("File not found"));
	}

	private static String sanitizeName(String original) {
		if (original == null || original.isBlank()) {
			return "upload.txt";
		}
		String base = original.replace('\\', '/');
		base = base.substring(base.lastIndexOf('/') + 1);
		return base.length() > 120 ? base.substring(base.length() - 120) : base;
	}
}
