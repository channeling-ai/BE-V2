package channeling.be.domain.idea.presentation;


import channeling.be.domain.idea.domain.Idea;
import channeling.be.domain.idea.presentation.IdeaResDto.ChangeIdeaBookmarkRes;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
public class IdeaConverter {

    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final int PREVIEW_LENGTH = 50;
    private static final int MAX_LIST_TAGS = 3;

    public static IdeaResDto.ChangeIdeaBookmarkRes toChangeIdeaBookmarkres(Long ideaId, Boolean changedBookmark) {
        return new ChangeIdeaBookmarkRes(ideaId, changedBookmark);
    }

    public static IdeaResDto.GetBookmarkedIdeaListRes toBookmarkedIdeaListRes(Page<Idea> ideaPage, int page, int size) {
        return new IdeaResDto.GetBookmarkedIdeaListRes(
                ideaPage.getTotalElements(),
                page,
                size,
                ideaPage.hasNext(),
                ideaPage.getContent().stream()
                        .map(IdeaConverter::toSingleIdeaRes)
                        .collect(Collectors.toList())
        );
    }

    private static IdeaResDto.SingleIdeaRes toSingleIdeaRes(Idea idea) {
        return new IdeaResDto.SingleIdeaRes(idea.getId(), idea.getTitle(), idea.getContent(), idea.getHashTag(), idea.getIsBookMarked(), idea.getCreatedAt());
    }

    public static IdeaResDto.IdeaListRes toIdeaListRes(Page<Idea> page, int pageNum, int size) {
        return new IdeaResDto.IdeaListRes(
                page.getTotalElements(),
                pageNum,
                size,
                page.hasNext(),
                page.getContent().stream().map(IdeaConverter::toIdeaListItem).toList()
        );
    }

    public static IdeaResDto.IdeaListItem toIdeaListItem(Idea idea) {
        List<String> allTags = parseTags(idea.getHashTag());
        List<String> tags = allTags.size() > MAX_LIST_TAGS ? allTags.subList(0, MAX_LIST_TAGS) : allTags;
        return new IdeaResDto.IdeaListItem(
                idea.getId(),
                idea.getTitle(),
                contentPreview(idea.getContent()),
                tags,
                idea.getIsBookMarked(),
                idea.getCreatedAt()
        );
    }

    public static IdeaResDto.IdeaDetailRes toIdeaDetailRes(Idea idea) {
        return new IdeaResDto.IdeaDetailRes(
                idea.getId(),
                idea.getTitle(),
                idea.getContent(),
                parseTags(idea.getHashTag()),
                idea.getIsBookMarked(),
                idea.getCreatedAt()
        );
    }

    private static List<String> parseTags(String hashTag) {
        if (hashTag == null || hashTag.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(hashTag, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("hashTag 파싱 실패: {}", hashTag);
            return Collections.emptyList();
        }
    }

    private static String contentPreview(String content) {
        if (content == null) return "";
        return content.length() > PREVIEW_LENGTH ? content.substring(0, PREVIEW_LENGTH) + "…" : content;
    }
}
