package MyFirstSpringAiModel.MyFirstSpringAiModel.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.UploadedFile;

public interface UploadedFileRepository extends JpaRepository<UploadedFile, Long> {

	Optional<UploadedFile> findByIdAndUserId(Long id, Long userId);

	long countByUserId(Long userId);
}
