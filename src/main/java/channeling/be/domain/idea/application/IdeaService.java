package channeling.be.domain.idea.application;


import channeling.be.domain.idea.presentation.IdeaReqDto;
import channeling.be.domain.idea.presentation.IdeaResDto;
import channeling.be.domain.member.domain.Member;
import channeling.be.global.infrastructure.llm.LlmResDto;

import java.util.List;

public interface IdeaService {
    IdeaResDto.ChangeIdeaBookmarkRes changeIdeaBookmark(Long ideaId, Member loginMember);

    IdeaResDto.GetBookmarkedIdeaListRes getBookmarkedIdeaList(Member loginMember, int page, int size);

    void deleteNotBookMarkedIdeas(Member loginMember);

    void deleteNotBookMarkedIdeasAsync(Member loginMember);

    List<LlmResDto.CreateIdeasResDto> createIdeas(IdeaReqDto.CreateIdeaReqDto dto, Member member);

    IdeaResDto.IdeaListRes getIdeas(int page, int size, String sort, String keyword, Member loginMember);

    IdeaResDto.IdeaDetailRes getIdeaDetail(Long ideaId, Member loginMember);
}

