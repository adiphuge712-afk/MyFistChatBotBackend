package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.UploadedFile;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.extract.DocxTextExtractor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.extract.PdfTextExtractor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.extract.PlainTextExtractor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.UploadedFileRepository;

class FileServiceTest {

	private final UploadedFileRepository repo = mock(UploadedFileRepository.class);
	private final FileService service = new FileService(repo,
			List.of(new PlainTextExtractor(), new PdfTextExtractor(), new DocxTextExtractor()), Clock.systemUTC());
	private final AuthenticatedUser user = new AuthenticatedUser(1L, "a@b.com");

	@Test
	void storesTextFileWithSanitizedName() {
		when(repo.save(any(UploadedFile.class))).thenAnswer(i -> i.getArgument(0));

		UploadedFile f = service.store(user, new MockMultipartFile("file", "../../etc/notes.TXT", "text/plain", "hello".getBytes()));

		assertEquals("notes.TXT", f.getFilename());
		assertEquals("hello", f.getContent());
	}

	@Test
	void rejectsUnsupportedExtension() {
		assertThrows(ApiException.class,
				() -> service.store(user, new MockMultipartFile("file", "virus.exe", "application/octet-stream", "x".getBytes())));
	}

	@Test
	void rejectsBinaryContent() {
		assertThrows(ApiException.class,
				() -> service.store(user, new MockMultipartFile("file", "a.txt", "text/plain", new byte[] { 'a', 0, 'b' })));
	}

	@Test
	void rejectsEmptyFile() {
		assertThrows(ApiException.class,
				() -> service.store(user, new MockMultipartFile("file", "a.txt", "text/plain", new byte[0])));
	}

	@Test
	void rejectsCorruptPdfAsBadRequest() {
		ApiException e = assertThrows(ApiException.class,
				() -> service.store(user, new MockMultipartFile("file", "a.pdf", "application/pdf", "nope".getBytes())));
		assertEquals("BAD_REQUEST", e.getCode());
	}

	@Test
	void rejectsUploadsBeyondThePerUserFileCap() {
		when(repo.countByUserId(any())).thenReturn((long) FileService.MAX_FILES_PER_USER);
		ApiException e = assertThrows(ApiException.class,
				() -> service.store(user, new MockMultipartFile("file", "a.txt", "text/plain", "hi".getBytes())));
		assertEquals("BAD_REQUEST", e.getCode());
	}

	@Test
	void rejectsWhitespaceOnlyFile() {
		assertThrows(ApiException.class,
				() -> service.store(user, new MockMultipartFile("file", "a.txt", "text/plain", "  \n ".getBytes())));
	}
}
