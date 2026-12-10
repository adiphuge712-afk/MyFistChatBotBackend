package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.FileResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.UploadedFile;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthInterceptor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.FileService;

@RestController
public class FileController {

	private final FileService fileService;

	public FileController(FileService fileService) {
		this.fileService = fileService;
	}

	@PostMapping("/api/files")
	public FileResponse upload(@RequestParam("file") MultipartFile file,
			@RequestAttribute(name = AuthInterceptor.CURRENT_USER, required = false) AuthenticatedUser user) {
		if (user == null) {
			throw ApiException.unauthorized("Sign in to upload files");
		}
		UploadedFile stored = fileService.store(user, file);
		return new FileResponse(stored.getId(), stored.getFilename());
	}
}
