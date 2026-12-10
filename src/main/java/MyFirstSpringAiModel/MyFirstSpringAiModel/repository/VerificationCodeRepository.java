package MyFirstSpringAiModel.MyFirstSpringAiModel.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.VerificationCode;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.VerificationCode.Purpose;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {

	Optional<VerificationCode> findByCodeHashAndPurpose(String codeHash, Purpose purpose);

	Optional<VerificationCode> findFirstByUserIdAndPurposeOrderByIdDesc(Long userId, Purpose purpose);

	void deleteByUserIdAndPurpose(Long userId, Purpose purpose);
}
