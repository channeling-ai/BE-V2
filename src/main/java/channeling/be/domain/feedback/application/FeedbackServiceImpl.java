package channeling.be.domain.feedback.application;

import channeling.be.domain.feedback.domain.Feedback;
import channeling.be.domain.feedback.domain.repository.FeedbackRepository;
import channeling.be.domain.feedback.presentation.FeedbackConverter;
import channeling.be.domain.feedback.presentation.FeedbackReqDto;
import channeling.be.domain.feedback.presentation.FeedbackResDto;
import channeling.be.domain.member.domain.Member;
import channeling.be.global.infrastructure.aws.S3Service;
import channeling.be.response.exception.handler.FeedbackHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;

import static channeling.be.response.code.status.ErrorStatus.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class FeedbackServiceImpl implements FeedbackService {

    private static final int MAX_IMAGE_COUNT = 5;
    private static final long MAX_TOTAL_SIZE = 50L * 1024 * 1024; // 총합 최대 50MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png");

    private final FeedbackRepository feedbackRepository;
    private final S3Service s3Service;

    @Override
    @Transactional
    public FeedbackResDto.CreateFeedbackResDto createFeedback(FeedbackReqDto.CreateFeedbackReqDto dto, Member loginMember) {
        List<MultipartFile> images = normalize(dto.images());
        validateImages(images);

        List<String> imageUrls = images.stream()
                .map(s3Service::uploadImage)
                .toList();

        Feedback feedback = FeedbackConverter.toFeedback(loginMember, dto.content(), dto.contactInfo(), imageUrls);
        feedbackRepository.save(feedback);

        return FeedbackConverter.toCreateFeedbackResDto(feedback);
    }

    /** 비어있는 파트(빈 MultipartFile)를 걸러낸다. */
    private List<MultipartFile> normalize(List<MultipartFile> images) {
        if (images == null) return List.of();
        return images.stream()
                .filter(image -> image != null && !image.isEmpty())
                .toList();
    }

    private void validateImages(List<MultipartFile> images) {
        if (images.isEmpty()) return;

        if (images.size() > MAX_IMAGE_COUNT) {
            throw new FeedbackHandler(_FEEDBACK_IMAGE_COUNT_EXCEEDED);
        }

        long totalSize = 0;
        for (MultipartFile image : images) {
            if (!isAllowedExtension(image.getOriginalFilename())) {
                throw new FeedbackHandler(_FEEDBACK_IMAGE_TYPE_INVALID);
            }
            totalSize += image.getSize();
        }

        if (totalSize > MAX_TOTAL_SIZE) {
            throw new FeedbackHandler(_FEEDBACK_IMAGE_SIZE_EXCEEDED);
        }
    }

    private boolean isAllowedExtension(String originalFilename) {
        String ext = StringUtils.getFilenameExtension(originalFilename);
        return ext != null && ALLOWED_EXTENSIONS.contains(ext.toLowerCase());
    }
}
