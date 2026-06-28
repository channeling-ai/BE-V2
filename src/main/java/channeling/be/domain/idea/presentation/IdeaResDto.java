package channeling.be.domain.idea.presentation;



import java.time.LocalDateTime;
import java.util.List;

public class IdeaResDto {

    public record ChangeIdeaBookmarkRes(
            Long ideaId,
            Boolean isBookmarked
    ) {}

    public record GetBookmarkedIdeaListRes(
            Long total,
            int page,
            int size,
            boolean hasNextPage,
            List<IdeaResDto.SingleIdeaRes> bookmarkedIdeaList
    ) {}

    public record SingleIdeaRes(
            Long ideaId,
            String title,
            String content,
            String hashTag,
            boolean isBookmarked,
            LocalDateTime createdAt
    ) {}

    public record IdeaListRes(
            Long total,
            int page,
            int size,
            boolean hasNextPage,
            List<IdeaListItem> ideas
    ) {}

    public record IdeaListItem(
            Long ideaId,
            String title,
            String contentPreview,
            List<String> tags,
            boolean isBookmarked,
            LocalDateTime createdAt
    ) {}

    public record IdeaDetailRes(
            Long ideaId,
            String title,
            String content,
            List<String> tags,
            boolean isBookmarked,
            LocalDateTime createdAt
    ) {}
}
