package channeling.be.domain.video.domain;

import org.springframework.data.domain.Sort;

public enum VideoSortType {
    LATEST(Sort.by(Sort.Direction.DESC, "uploadDate")),
    POPULAR(Sort.by(Sort.Direction.DESC, "view")),
    DATE(Sort.by(Sort.Direction.ASC, "uploadDate"));

    private final Sort sort;

    VideoSortType(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }
}
